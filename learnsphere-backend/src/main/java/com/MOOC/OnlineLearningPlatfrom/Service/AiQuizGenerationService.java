package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Repository.QuestionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * W8-01 (A-12; spec §6): turns a lecture transcript into MCQ candidates. Input and output are
 * capped, every model item is validated (2–6 distinct options, exactly one correct option), and
 * when a test is given the valid items are saved as {@link Question}s with their options in
 * {@code extra}. If the model is unconfigured, fails or returns nothing usable, the result is empty
 * and labelled; no placeholder questions are invented. Logs carry counts only, never the transcript
 * or the raw model output.
 */
@Service
public class AiQuizGenerationService {

    public static final int MAX_TRANSCRIPT_CHARS = 20_000;
    public static final int MAX_COUNT = 10;
    public static final int DEFAULT_COUNT = 3;
    static final int MIN_OPTIONS = 2;
    static final int MAX_OPTIONS = 6;
    static final int MAX_BODY_CHARS = 1_000;
    static final int MAX_OPTION_CHARS = 300;
    static final int MAX_EXPLANATION_CHARS = 1_000;

    private static final Logger log = LoggerFactory.getLogger(AiQuizGenerationService.class);
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\d[\\d\\s().-]{7,}\\d");

    private final NvidiaNimService nim;
    private final QuestionRepository questionRepository;
    private final ObjectMapper objectMapper;

    public AiQuizGenerationService(NvidiaNimService nim, QuestionRepository questionRepository, ObjectMapper objectMapper) {
        this.nim = nim;
        this.questionRepository = questionRepository;
        this.objectMapper = objectMapper;
    }

    public record GeneratedQuestion(Long questionId, String body, String questionType, List<String> options,
                                    int correctIndex, String correctAnswer, String explanation) {
        GeneratedQuestion withId(Long id) {
            return new GeneratedQuestion(id, body, questionType, options, correctIndex, correctAnswer, explanation);
        }
    }

    public record Result(List<GeneratedQuestion> questions, boolean available, boolean aiPowered,
                         String model, int rejected, boolean saved) {}

    /** Validates the request; throws 400 before any model call. Returns the effective count. */
    public int validateRequest(String transcript, Integer count) {
        if (transcript == null || transcript.isBlank()) {
            throw new BadRequestException("Transcript or notes cannot be empty.");
        }
        if (transcript.length() > MAX_TRANSCRIPT_CHARS) {
            throw new BadRequestException("Transcript is limited to " + MAX_TRANSCRIPT_CHARS + " characters.");
        }
        int effective = count == null ? DEFAULT_COUNT : count;
        if (effective < 1 || effective > MAX_COUNT) {
            throw new BadRequestException("count must be between 1 and " + MAX_COUNT + ".");
        }
        return effective;
    }

    /** Generates candidates; when {@code target} is non-null (ownership already checked) saves them. */
    @Transactional
    public Result generate(String transcript, int count, Test target) {
        if (!nim.isConfigured()) {
            logOutcome("unavailable", transcript, count, 0, 0);
            return new Result(List.of(), false, false, null, 0, false);
        }

        String raw;
        try {
            raw = nim.callChatCompletion(buildMessages(redact(transcript), count), 0.2, 2048);
        } catch (RuntimeException e) {
            logOutcome("model_error", transcript, count, 0, 0);
            return new Result(List.of(), false, false, null, 0, false);
        }

        List<JsonNode> items = parseItems(raw);
        List<GeneratedQuestion> accepted = new ArrayList<>();
        Set<String> seenBodies = new HashSet<>();
        int rejected = 0;
        for (JsonNode item : items) {
            GeneratedQuestion q = validateItem(item);
            if (q == null || !seenBodies.add(normalise(q.body()))) {
                rejected++;
            } else if (accepted.size() < count) {
                accepted.add(q);
            }
        }

        boolean save = target != null && !accepted.isEmpty();
        if (save) {
            List<GeneratedQuestion> withIds = new ArrayList<>(accepted.size());
            for (GeneratedQuestion q : accepted) {
                withIds.add(q.withId(persist(q, target).getQuestionId()));
            }
            accepted = withIds;
        }

        logOutcome(save ? "saved" : "generated", transcript, count, accepted.size(), rejected);
        return new Result(List.copyOf(accepted), true, true, nim.getActiveModel(), rejected, save);
    }

    private Question persist(GeneratedQuestion q, Test target) {
        Question question = new Question();
        question.setTest(target);
        question.setBody(q.body());
        question.setQuestionType("MCQ");
        question.setMarks(BigDecimal.ONE);
        question.setOptions(q.options());
        question.setCorrectAnswer(q.correctAnswer());
        question.validateMcqCorrectAnswer();
        return questionRepository.save(question);
    }

    private List<Map<String, String>> buildMessages(String transcript, int count) {
        String prompt = String.format("""
            Analyze the following lecture transcript/study notes and generate exactly %d multiple-choice assessment questions.
            Each question has between %d and %d distinct options and exactly one correct option.
            Return ONLY a valid JSON array of objects with the exact schema:
            [
              {
                "question": "The question text?",
                "options": ["Option A", "Option B", "Option C", "Option D"],
                "correctIndex": 0,
                "explanation": "Clear explanation of why this answer is correct."
              }
            ]

            Lecture Content:
            %s
            """, count, MIN_OPTIONS, MAX_OPTIONS, transcript);
        return List.of(
                Map.of("role", "system", "content", "You are an expert exam creator. Respond only with valid JSON matching the requested schema without markdown backticks or extra commentary."),
                Map.of("role", "user", "content", prompt));
    }

    static String redact(String text) {
        String out = EMAIL.matcher(text).replaceAll("[email]");
        return PHONE.matcher(out).replaceAll("[phone]");
    }

    private List<JsonNode> parseItems(String raw) {
        if (raw == null) return List.of();
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            cleaned = firstNewline < 0 ? "" : cleaned.substring(firstNewline + 1);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        try {
            JsonNode root = objectMapper.readTree(cleaned.trim());
            if (root != null && root.isObject() && root.has("questions")) root = root.get("questions");
            if (root == null || !root.isArray()) return List.of();
            List<JsonNode> items = new ArrayList<>();
            root.forEach(items::add);
            return items;
        } catch (Exception e) {
            return List.of();
        }
    }

    private GeneratedQuestion validateItem(JsonNode item) {
        if (item == null || !item.isObject()) return null;
        String body = text(item.get("question"));
        if (body == null || body.length() > MAX_BODY_CHARS) return null;

        JsonNode optionsNode = item.get("options");
        if (optionsNode == null || !optionsNode.isArray()
                || optionsNode.size() < MIN_OPTIONS || optionsNode.size() > MAX_OPTIONS) return null;
        List<String> options = new ArrayList<>();
        Set<String> distinct = new HashSet<>();
        for (JsonNode node : optionsNode) {
            String option = text(node);
            if (option == null || option.length() > MAX_OPTION_CHARS || !distinct.add(normalise(option))) return null;
            options.add(option);
        }

        JsonNode indexNode = item.get("correctIndex");
        if (indexNode == null || !indexNode.isIntegralNumber()) return null;
        int index = indexNode.asInt();
        if (index < 0 || index >= options.size()) return null;

        String explanation = text(item.get("explanation"));
        if (explanation != null && explanation.length() > MAX_EXPLANATION_CHARS) {
            explanation = explanation.substring(0, MAX_EXPLANATION_CHARS);
        }
        return new GeneratedQuestion(null, body, "MCQ", List.copyOf(options), index, options.get(index),
                explanation == null ? "" : explanation);
    }

    private static String text(JsonNode node) {
        if (node == null || !node.isTextual()) return null;
        String value = node.asText().trim();
        return value.isEmpty() ? null : value;
    }

    private static String normalise(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private void logOutcome(String outcome, String transcript, int requested, int accepted, int rejected) {
        log.info("AI quiz generation outcome={} model={} transcriptChars={} requested={} accepted={} rejected={}",
                outcome, nim.isConfigured() ? nim.getActiveModel() : "none", transcript.length(), requested, accepted, rejected);
    }
}
