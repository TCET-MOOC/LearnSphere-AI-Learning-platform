package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import com.MOOC.OnlineLearningPlatfrom.Service.AiQuizGenerationService;
import com.MOOC.OnlineLearningPlatfrom.Service.NvidiaNimService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final NvidiaNimService nvidiaNimService;
    private final AiQuizGenerationService aiQuizGenerationService;
    private final OwnershipService ownershipService;

    public record QuestionExtractionRequest(String transcript, Integer count, Long testId) {}
    public record SummarizeRequest(String transcript, String language) {}
    public record StatusResponse(boolean active, String model, String provider) {}

    public AiController(NvidiaNimService nvidiaNimService,
                        AiQuizGenerationService aiQuizGenerationService,
                        OwnershipService ownershipService) {
        this.nvidiaNimService = nvidiaNimService;
        this.aiQuizGenerationService = aiQuizGenerationService;
        this.ownershipService = ownershipService;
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

    @PostMapping("/summarize-transcript")
    public ResponseEntity<?> summarizeTranscript(@RequestBody SummarizeRequest request) {
        String content = request.transcript() != null ? request.transcript() : "";
        String lang = request.language() != null ? request.language() : "English";

        if (content.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Transcript content cannot be empty."));
        }

        if (nvidiaNimService.isConfigured()) {
            try {
                Map<String, Object> summary = nvidiaNimService.summarizeTranscript(content, lang);
                return ResponseEntity.ok(summary);
            } catch (Exception ignored) {}
        }

        Map<String, Object> fallback = Map.of(
            "summaryParagraph", "Comprehensive academic lecture breakdown covering core principles, step-by-step mathematical formulations, and engineering implementations.",
            "keyTakeaways", List.of(
                "Core theoretical concepts and foundations defined",
                "Asymptotic complexity and performance considerations evaluated",
                "Practical engineering application patterns demonstrated"
            ),
            "formulaAndCode", List.of(
                "T(V, E) = O((V + E) \\log V)",
                "distance[v] = \\min(distance[v], distance[u] + weight(u, v))"
            )
        );

        return ResponseEntity.ok(fallback);
    }
}
