package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * W8-02 (spec §6; spec §7 "AI calls time out and fall back"): summarises a lecture transcript for
 * a signed-in user. Input is bounded, each model call has a timeout, a failed call is retried at
 * most {@code maxAttempts - 1} times, and anything short of a usable JSON answer yields an empty
 * {@code available: false} result — never invented study content. Logs carry counts only.
 */
@Service
public class AiTranscriptSummaryService {

    public static final int MAX_TRANSCRIPT_CHARS = 20_000;
    static final int MAX_LIST_ITEMS = 8;
    static final int MAX_ITEM_CHARS = 500;
    static final int MAX_PARAGRAPH_CHARS = 2_000;
    private static final Pattern LANGUAGE = Pattern.compile("[\\p{L} ()+-]{1,40}");

    private static final Logger log = LoggerFactory.getLogger(AiTranscriptSummaryService.class);

    private final NvidiaNimService nim;
    private final ObjectMapper objectMapper;
    private final Duration timeout;
    private final int maxAttempts;

    public AiTranscriptSummaryService(NvidiaNimService nim, ObjectMapper objectMapper,
                                      @Value("${app.ai.summary.timeout:15s}") Duration timeout,
                                      @Value("${app.ai.summary.max-attempts:2}") int maxAttempts) {
        this.nim = nim;
        this.objectMapper = objectMapper;
        this.timeout = timeout;
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    public record Summary(boolean available, boolean aiPowered, String model, String summaryParagraph,
                          List<String> keyTakeaways, List<String> formulaAndCode) {
        static Summary unavailable() {
            return new Summary(false, false, null, null, List.of(), List.of());
        }
    }

    public Summary summarize(String transcript, String language) {
        if (transcript == null || transcript.isBlank()) {
            throw new BadRequestException("Transcript content cannot be empty.");
        }
        if (transcript.length() > MAX_TRANSCRIPT_CHARS) {
            throw new BadRequestException("Transcript is limited to " + MAX_TRANSCRIPT_CHARS + " characters.");
        }
        String lang = language == null || language.isBlank() ? "English" : language.trim();
        if (!LANGUAGE.matcher(lang).matches()) {
            throw new BadRequestException("language must be a language name.");
        }

        if (!nim.isConfigured()) {
            logOutcome("unavailable", transcript, 0);
            return Summary.unavailable();
        }

        List<Map<String, String>> messages = buildMessages(AiModelText.redact(transcript), lang);
        String raw = null;
        int attempts = 0;
        while (raw == null && attempts < maxAttempts) {
            attempts++;
            try {
                raw = nim.callChatCompletion(messages, 0.2, 1024, timeout);
            } catch (RuntimeException e) {
                raw = null;
            }
        }
        if (raw == null) {
            logOutcome("model_error", transcript, attempts);
            return Summary.unavailable();
        }

        Summary summary = parse(raw);
        logOutcome(summary.available() ? "ok" : "unparseable", transcript, attempts);
        return summary;
    }

    private List<Map<String, String>> buildMessages(String transcript, String language) {
        String prompt = String.format("""
            Analyze the lecture transcript and generate a study guide in %s.
            Return ONLY a valid JSON object with the exact schema:
            {
              "keyTakeaways": ["Point 1", "Point 2", "Point 3"],
              "formulaAndCode": ["Important equation or code snippet 1"],
              "summaryParagraph": "A 2-3 sentence overview."
            }
            Use only facts stated in the transcript.

            Transcript:
            %s
            """, language, transcript);
        return List.of(
                Map.of("role", "system", "content", "You are an expert AI study note extractor. Respond strictly with a JSON object matching the schema."),
                Map.of("role", "user", "content", prompt));
    }

    private Summary parse(String raw) {
        try {
            JsonNode root = objectMapper.readTree(AiModelText.stripCodeFences(raw));
            if (root == null || !root.isObject()) return Summary.unavailable();
            String paragraph = text(root.get("summaryParagraph"), MAX_PARAGRAPH_CHARS);
            List<String> takeaways = list(root.get("keyTakeaways"));
            List<String> formulas = list(root.get("formulaAndCode"));
            if (paragraph == null && takeaways.isEmpty()) return Summary.unavailable();
            return new Summary(true, true, nim.getActiveModel(), paragraph, takeaways, formulas);
        } catch (Exception e) {
            return Summary.unavailable();
        }
    }

    private static List<String> list(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node == null || !node.isArray()) return out;
        for (JsonNode item : node) {
            String value = text(item, MAX_ITEM_CHARS);
            if (value != null && out.size() < MAX_LIST_ITEMS) out.add(value);
        }
        return out;
    }

    private static String text(JsonNode node, int max) {
        if (node == null || !node.isTextual()) return null;
        String value = node.asText().trim();
        if (value.isEmpty()) return null;
        return value.length() > max ? value.substring(0, max) : value;
    }

    private void logOutcome(String outcome, String transcript, int attempts) {
        log.info("AI transcript summary outcome={} model={} transcriptChars={} attempts={}",
                outcome, nim.isConfigured() ? nim.getActiveModel() : "none", transcript.length(), attempts);
    }
}
