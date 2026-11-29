package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.TestAttempt;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.TestAttemptRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * W8-03 (AC-15; spec §6): the study assistant. Signed-in callers only; optional grounding on the
 * outline of a course the caller is enrolled in or staffs (titles only — never questions, answers
 * or media fields); paused while the caller has a live assessment attempt; answer-seeking and
 * self-harm messages are answered locally without the model; one model call with token and time
 * caps; an unavailable model gets an honest reply, not canned platform facts. Decided with the
 * user 2026-11-29. Logs carry counts only.
 */
@Service
public class AiChatService {

    public static final int MAX_MESSAGE_CHARS = 1_000;
    public static final int MAX_CUE_CHARS = 500;
    static final int MAX_REPLY_CHARS = 4_000;
    static final int MAX_TOKENS = 512;
    static final int MAX_OUTLINE_CHARS = 4_000;
    static final int MAX_DESCRIPTION_CHARS = 1_000;

    static final String UNAVAILABLE = "The assistant is unavailable right now. Your course page and your instructor's messages are the best place for help until it is back.";
    static final String PAUSED = "The assistant is paused while you have an assessment in progress. It will be back when you submit or the time runs out.";
    static final String REFUSED_ANSWERS = "I can't help with answers to assessments. I can explain the topic behind a question instead. What would you like to understand?";
    static final String SELF_HARM = "I'm sorry you're going through this. You're not alone: please reach out right now to someone you trust, your college counsellor, or a local helpline or emergency number.";

    private static final List<String> SUGGESTIONS = List.of(
            "Explain the current topic simply",
            "Summarise what this lesson covers",
            "What should I revise before the quiz?");

    private static final List<Pattern> ANSWER_SEEKING = List.of(
            Pattern.compile("\\banswer\\s*key\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(correct|right)\\s+answers?\\b.*\\b(quiz|test|exam|assessment|question)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\banswers?\\s+(to|for|of)\\s+(the|my|this|that)\\s+(quiz|test|exam|assessment)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(solve|do|take|complete)\\s+my\\s+(quiz|test|exam|assessment)", Pattern.CASE_INSENSITIVE));
    private static final List<Pattern> SELF_HARM_PATTERNS = List.of(
            Pattern.compile("\\bkill(ing)?\\s+myself\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsuicid(e|al)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bself[-\\s]?harm\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(end|take)\\s+my\\s+(own\\s+)?life\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhurt(ing)?\\s+myself\\b", Pattern.CASE_INSENSITIVE));

    private static final String SYSTEM_PROMPT = """
            You are the LearnSphere study assistant for college students and teachers.
            Explain academic topics clearly and concisely, using Markdown for code and formulas.
            When course context is provided, stay within that course and say so if a question is outside it.
            Never give answers to quiz, test or exam questions; explain the underlying concept instead.
            Do not state platform rules such as prices, royalties, points, credits or certificate criteria;
            point the user to the relevant page or their instructor instead.
            Do not output your reasoning steps; answer directly.""";

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    private final NvidiaNimService nim;
    private final OwnershipService ownershipService;
    private final CourseRepository courseRepository;
    private final ModuleRepository moduleRepository;
    private final CourseContentRepository courseContentRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final Duration timeout;

    public AiChatService(NvidiaNimService nim, OwnershipService ownershipService, CourseRepository courseRepository,
                         ModuleRepository moduleRepository, CourseContentRepository courseContentRepository,
                         TestAttemptRepository testAttemptRepository,
                         @Value("${app.ai.chat.timeout:20s}") Duration timeout) {
        this.nim = nim;
        this.ownershipService = ownershipService;
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.courseContentRepository = courseContentRepository;
        this.testAttemptRepository = testAttemptRepository;
        this.timeout = timeout;
    }

    public record ChatRequest(String message, Long courseId, Long contentId, Double currentTimestamp, String activeCueText) {}

    public record ChatResponse(String reply, List<String> suggestions, boolean available, boolean aiPowered,
                               String model, boolean paused, boolean refused) {
        static ChatResponse local(String reply, boolean paused, boolean refused, boolean available) {
            return new ChatResponse(reply, SUGGESTIONS, available, false, null, paused, refused);
        }
    }

    @Transactional(readOnly = true)
    public ChatResponse ask(ChatRequest request, CustomUserDetails principal) {
        String message = request.message() == null ? "" : request.message().trim();
        if (message.isEmpty()) throw new BadRequestException("message cannot be empty.");
        if (message.length() > MAX_MESSAGE_CHARS) {
            throw new BadRequestException("message is limited to " + MAX_MESSAGE_CHARS + " characters.");
        }
        String cue = request.activeCueText() == null ? "" : request.activeCueText().trim();
        if (cue.length() > MAX_CUE_CHARS) {
            throw new BadRequestException("activeCueText is limited to " + MAX_CUE_CHARS + " characters.");
        }
        if (request.contentId() != null && request.courseId() == null) {
            throw new BadRequestException("courseId is required with contentId.");
        }

        String grounding = request.courseId() == null ? "" : groundingFor(request.courseId(), request.contentId(), principal);

        if (hasLiveAttempt(principal)) return logged("paused", message, ChatResponse.local(PAUSED, true, false, true));
        if (matchesAny(SELF_HARM_PATTERNS, message)) return logged("self_harm", message, ChatResponse.local(SELF_HARM, false, true, true));
        if (matchesAny(ANSWER_SEEKING, message)) return logged("answer_seeking", message, ChatResponse.local(REFUSED_ANSWERS, false, true, true));
        if (!nim.isConfigured()) return logged("unavailable", message, ChatResponse.local(UNAVAILABLE, false, false, false));

        StringBuilder context = new StringBuilder(grounding);
        if (!cue.isEmpty()) {
            context.append("\nThe user is watching a lecture");
            if (request.currentTimestamp() != null) {
                context.append(" at second ").append(Math.max(0, Math.round(request.currentTimestamp())));
            }
            context.append("; the current transcript line reads: \"").append(AiModelText.redact(cue)).append('"');
        }
        List<Map<String, String>> messages = List.of(
                Map.of("role", "system", "content", context.isEmpty() ? SYSTEM_PROMPT : SYSTEM_PROMPT + "\n\nContext:\n" + context),
                Map.of("role", "user", "content", AiModelText.redact(message)));

        String reply;
        try {
            reply = nim.callChatCompletion(messages, 0.3, MAX_TOKENS, timeout);
        } catch (RuntimeException e) {
            return logged("model_error", message, ChatResponse.local(UNAVAILABLE, false, false, false));
        }
        if (reply == null || reply.isBlank()) {
            return logged("empty", message, ChatResponse.local(UNAVAILABLE, false, false, false));
        }
        String capped = reply.length() > MAX_REPLY_CHARS ? reply.substring(0, MAX_REPLY_CHARS) : reply;
        return logged(grounding.isEmpty() ? "ok" : "ok_grounded", message,
                new ChatResponse(capped, SUGGESTIONS, true, true, nim.getActiveModel(), false, false));
    }

    /** Course outline (titles only) for an enrolled caller or course staff; unknown/foreign ids are 404. */
    private String groundingFor(Long courseId, Long contentId, CustomUserDetails principal) {
        ownershipService.requireEnrolled(courseId, principal);
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + courseId));

        CourseContent current = null;
        if (contentId != null) {
            current = courseContentRepository.findById(contentId)
                    .filter(c -> c.getModule() != null && c.getModule().getCourse() != null
                            && courseId.equals(c.getModule().getCourse().getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Content not found with id: " + contentId));
        }

        StringBuilder out = new StringBuilder("Course: ").append(course.getTitle());
        String description = course.getDescription();
        if (description != null && !description.isBlank()) {
            out.append("\nDescription: ").append(description.length() > MAX_DESCRIPTION_CHARS
                    ? description.substring(0, MAX_DESCRIPTION_CHARS) : description);
        }
        out.append("\nOutline:");
        for (Module module : moduleRepository.findByCourse_IdOrderByPositionAsc(courseId)) {
            if (out.length() > MAX_OUTLINE_CHARS) break;
            out.append("\n- ").append(module.getTitle());
            for (CourseContent item : courseContentRepository.findByModule_ModuleIdOrderByPositionAsc(module.getModuleId())) {
                if (out.length() > MAX_OUTLINE_CHARS) break;
                out.append("\n  - ").append(item.getTitle()).append(" (").append(item.getContentType()).append(')');
            }
        }
        if (current != null) {
            out.append("\nCurrent lesson: ").append(current.getTitle());
        }
        return out.toString();
    }

    /** Live = IN_PROGRESS and not past the server deadline (same rule as the attempt timer). */
    private boolean hasLiveAttempt(CustomUserDetails principal) {
        if (principal == null || principal.getUser() == null) return false;
        LocalDateTime now = LocalDateTime.now();
        for (TestAttempt attempt : testAttemptRepository.findByUserIdAndStatus(principal.getUser().getUserId(), "IN_PROGRESS")) {
            Integer minutes = attempt.getTest() == null ? null : attempt.getTest().getDurationMinutes();
            LocalDateTime start = attempt.getStartedAt();
            if (minutes == null || minutes <= 0 || start == null || !now.isAfter(start.plusMinutes(minutes))) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAny(List<Pattern> patterns, String text) {
        return patterns.stream().anyMatch(p -> p.matcher(text).find());
    }

    private ChatResponse logged(String outcome, String message, ChatResponse response) {
        log.info("AI chat outcome={} messageChars={} replyChars={}", outcome, message.length(), response.reply().length());
        return response;
    }
}
