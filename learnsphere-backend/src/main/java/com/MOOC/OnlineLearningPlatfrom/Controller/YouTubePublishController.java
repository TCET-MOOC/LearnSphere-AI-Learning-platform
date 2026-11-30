package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubePublishService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teacher")
@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
public class YouTubePublishController {

    private final YouTubePublishService publishService;

    public YouTubePublishController(YouTubePublishService publishService) {
        this.publishService = publishService;
    }

    @PostMapping("/media/youtube/connect")
    public ResponseEntity<YouTubePublishService.ConnectResponseDto> connectChannel(
            @AuthenticationPrincipal CustomUserDetails principal) {
        YouTubePublishService.ConnectResponseDto response = publishService.getConnectUrl(principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(response);
    }

    /**
     * H-02: Google redirects the browser here without the in-memory bearer token; the signed,
     * expiring, single-use {@code state} identifies the teacher (checked in the service).
     */
    @GetMapping("/media/youtube/callback")
    @PreAuthorize("permitAll()")
    public ResponseEntity<YouTubePublishService.ConnectionDto> callback(
            @RequestParam("code") String code,
            @RequestParam("state") String state,
            @AuthenticationPrincipal CustomUserDetails principal) {
        YouTubePublishService.ConnectionDto connection = publishService.handleCallback(code, state, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(connection);
    }

    @GetMapping("/media/youtube/connection")
    public ResponseEntity<YouTubePublishService.ConnectionDto> getConnection(
            @AuthenticationPrincipal CustomUserDetails principal) {
        YouTubePublishService.ConnectionDto connection = publishService.getConnectionStatus(principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(connection);
    }

    @DeleteMapping("/media/youtube/connection")
    public ResponseEntity<Void> disconnectConnection(
            @AuthenticationPrincipal CustomUserDetails principal) {
        publishService.disconnectChannel(principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/contents/{contentId}/youtube-publish")
    public ResponseEntity<YouTubePublishService.PublishJobResponseDto> publishContent(
            @PathVariable Long contentId,
            @RequestBody(required = false) YouTubePublishService.PublishJobRequestDto request,
            @AuthenticationPrincipal CustomUserDetails principal) {
        YouTubePublishService.PublishJobResponseDto job = publishService.startPublish(contentId, request, principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(job);
    }

    @GetMapping("/media/youtube/jobs/{jobId}")
    public ResponseEntity<YouTubePublishService.PublishJobResponseDto> getJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal CustomUserDetails principal) {
        YouTubePublishService.PublishJobResponseDto job = publishService.getJob(jobId, principal);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(job);
    }
}
