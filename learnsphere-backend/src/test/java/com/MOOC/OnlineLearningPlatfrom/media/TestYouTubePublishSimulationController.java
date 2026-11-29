package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Entity.MediaPublishJob;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.MediaPublishJobRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Test-only stand-in for the YouTube publish worker (W8-17). The production controller has no
 * simulators: these endpoints exist only in the {@code test} profile, only on the test classpath,
 * and are hidden from the OpenAPI document. Same pattern as the payments service's W6-04 fake.
 */
@Hidden
@Profile("test")
@RestController
@RequestMapping("/api/teacher/media/youtube/jobs")
@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
class TestYouTubePublishSimulationController {

    private final MediaPublishJobRepository jobRepository;
    private final CourseContentRepository courseContentRepository;
    private final OwnershipService ownershipService;

    TestYouTubePublishSimulationController(MediaPublishJobRepository jobRepository,
                                           CourseContentRepository courseContentRepository,
                                           OwnershipService ownershipService) {
        this.jobRepository = jobRepository;
        this.courseContentRepository = courseContentRepository;
        this.ownershipService = ownershipService;
    }

    @PostMapping("/{jobId}/simulate-complete")
    ResponseEntity<Map<String, Object>> complete(@PathVariable Long jobId, @RequestParam String youtubeVideoId,
                                                 @AuthenticationPrincipal CustomUserDetails principal) {
        MediaPublishJob job = ownedJob(jobId, principal);
        job.setStatus("COMPLETED");
        job.setYoutubeVideoId(youtubeVideoId);
        jobRepository.save(job);
        // The content keeps its UPLOAD source; only the provider id is recorded.
        courseContentRepository.findById(job.getContentId()).ifPresent(content -> {
            content.setProviderVideoId(youtubeVideoId);
            courseContentRepository.save(content);
        });
        return ResponseEntity.ok(Map.of("jobId", jobId, "status", job.getStatus()));
    }

    @PostMapping("/{jobId}/simulate-error")
    ResponseEntity<Map<String, Object>> fail(@PathVariable Long jobId, @RequestParam String error,
                                             @AuthenticationPrincipal CustomUserDetails principal) {
        MediaPublishJob job = ownedJob(jobId, principal);
        job.setStatus("FAILED");
        job.setErrorMessage(error);
        jobRepository.save(job);
        return ResponseEntity.ok(Map.of("jobId", jobId, "status", job.getStatus()));
    }

    private MediaPublishJob ownedJob(Long jobId, CustomUserDetails principal) {
        MediaPublishJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Publish job not found: " + jobId));
        Long userId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        if (!ownershipService.isAdmin(principal) && !job.getTeacherId().equals(userId)) {
            throw new ResourceNotFoundException("Publish job not found: " + jobId);
        }
        return job;
    }
}
