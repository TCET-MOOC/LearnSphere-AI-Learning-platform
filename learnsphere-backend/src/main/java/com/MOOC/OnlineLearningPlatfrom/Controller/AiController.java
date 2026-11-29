package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import com.MOOC.OnlineLearningPlatfrom.Service.AiQuizGenerationService;
import com.MOOC.OnlineLearningPlatfrom.Service.AiTranscriptSummaryService;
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

    public record QuestionExtractionRequest(String transcript, Integer count, Long testId) {}
    public record SummarizeRequest(String transcript, String language) {}
    public record StatusResponse(boolean active, String model, String provider) {}

    public AiController(NvidiaNimService nvidiaNimService,
                        AiQuizGenerationService aiQuizGenerationService,
                        OwnershipService ownershipService,
                        AiTranscriptSummaryService aiTranscriptSummaryService) {
        this.nvidiaNimService = nvidiaNimService;
        this.aiQuizGenerationService = aiQuizGenerationService;
        this.ownershipService = ownershipService;
        this.aiTranscriptSummaryService = aiTranscriptSummaryService;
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
     */
    @PostMapping("/extract-questions")
    public ResponseEntity<AiQuizGenerationService.Result> extractQuestions(@RequestBody QuestionExtractionRequest request,
                                                                           @AuthenticationPrincipal CustomUserDetails principal) {
        int count = aiQuizGenerationService.validateRequest(request.transcript(), request.count());
        Test target = request.testId() == null ? null : ownershipService.requireTestStaff(request.testId(), principal);
        AiQuizGenerationService.Result result = aiQuizGenerationService.generate(request.transcript(), count, target);
        return ResponseEntity.status(result.saved() ? HttpStatus.CREATED : HttpStatus.OK).body(result);
    }

    /** W8-02: any signed-in user (SecurityConfig); bounded, timed out, retried once, no invented content. */
    @PostMapping("/summarize-transcript")
    public ResponseEntity<AiTranscriptSummaryService.Summary> summarizeTranscript(@RequestBody SummarizeRequest request) {
        return ResponseEntity.ok(aiTranscriptSummaryService.summarize(request.transcript(), request.language()));
    }
}
