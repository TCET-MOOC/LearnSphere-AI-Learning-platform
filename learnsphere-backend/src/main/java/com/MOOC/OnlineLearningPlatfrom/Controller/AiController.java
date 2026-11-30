package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import com.MOOC.OnlineLearningPlatfrom.Service.AiQuizGenerationService;
import com.MOOC.OnlineLearningPlatfrom.Service.AiTranscriptSummaryService;
import com.MOOC.OnlineLearningPlatfrom.Service.LessonTranscriptReader;
import com.MOOC.OnlineLearningPlatfrom.Service.NvidiaNimService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final NvidiaNimService nvidiaNimService;
    private final AiQuizGenerationService aiQuizGenerationService;
    private final OwnershipService ownershipService;
    private final AiTranscriptSummaryService aiTranscriptSummaryService;
    private final LessonTranscriptReader lessonTranscriptReader;

    /** W8-01; W8-16: either {@code contentId} (the lesson's stored transcript) or pasted {@code transcript}, not both. */
    public record QuestionExtractionRequest(String transcript, Integer count, Long testId, Long contentId) {}
    /** W8-16: {@code contentId} only; client-sent {@code transcript} is refused. */
    public record SummarizeRequest(Long contentId, String transcript, String language) {}
    public record StatusResponse(boolean active, String model, String provider) {}

    public AiController(NvidiaNimService nvidiaNimService,
                        AiQuizGenerationService aiQuizGenerationService,
                        OwnershipService ownershipService,
                        AiTranscriptSummaryService aiTranscriptSummaryService,
                        LessonTranscriptReader lessonTranscriptReader) {
        this.nvidiaNimService = nvidiaNimService;
        this.aiQuizGenerationService = aiQuizGenerationService;
        this.ownershipService = ownershipService;
        this.aiTranscriptSummaryService = aiTranscriptSummaryService;
        this.lessonTranscriptReader = lessonTranscriptReader;
    }

    @GetMapping("/status")
    public ResponseEntity<StatusResponse> getStatus() {
        return ResponseEntity.ok(new StatusResponse(
                nvidiaNimService.isConfigured(),
                nvidiaNimService.getActiveModel(),
                "NVIDIA NIM"
        ));
    }

    /**
     * W8-01: teacher/admin only (SecurityConfig). With {@code testId} the caller must be staff on
     * that test's course; the check runs before the model is called, and valid questions are saved.
     * W8-16: with {@code contentId} the text is that lesson's stored transcript (course staff only,
     * else 404); pasted notes stay allowed for the Upload page (decided with the user 2026-11-30).
     */
    @PostMapping("/extract-questions")
    public ResponseEntity<AiQuizGenerationService.Result> extractQuestions(@RequestBody QuestionExtractionRequest request,
                                                                           @AuthenticationPrincipal CustomUserDetails principal) {
        String transcript = request.transcript();
        if (request.contentId() != null) {
            if (transcript != null) throw new BadRequestException("Send contentId or transcript, not both.");
            transcript = lessonTranscriptReader.forStaff(request.contentId(), principal);
        }
        int count = aiQuizGenerationService.validateRequest(transcript, request.count());
        Test target = request.testId() == null ? null : ownershipService.requireTestStaff(request.testId(), principal);
        AiQuizGenerationService.Result result = aiQuizGenerationService.generate(transcript, count, target);
        return ResponseEntity.status(result.saved() ? HttpStatus.CREATED : HttpStatus.OK).body(result);
    }

    /**
     * W8-02: signed-in users (SecurityConfig); bounded, timed out, retried once, no invented content.
     * W8-16: summarizes the stored transcript of {@code contentId} after the enrolment check
     * (others → 404); client-sent text is refused (400).
     */
    @PostMapping("/summarize-transcript")
    public ResponseEntity<AiTranscriptSummaryService.Summary> summarizeTranscript(@RequestBody SummarizeRequest request,
                                                                                  @AuthenticationPrincipal CustomUserDetails principal) {
        if (request.contentId() == null) throw new BadRequestException("contentId is required.");
        if (request.transcript() != null) throw new BadRequestException("The summary uses the lesson's stored transcript; do not send text.");
        String transcript = lessonTranscriptReader.forLearner(request.contentId(), principal);
        return ResponseEntity.ok(aiTranscriptSummaryService.summarize(transcript, request.language()));
    }
}
