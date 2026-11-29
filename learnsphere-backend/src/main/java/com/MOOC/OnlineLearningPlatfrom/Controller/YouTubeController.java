package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * W8-04: teacher-only YouTube import. The {@code /api/youtube/**} aliases and the hard-coded
 * transcript endpoint are retired; transcripts are stored per content item
 * ({@link ContentTranscriptController}).
 */
@RestController
@RequestMapping("/api/teacher/youtube")
public class YouTubeController {

    private final YouTubeService youtubeService;

    public YouTubeController(YouTubeService youtubeService) {
        this.youtubeService = youtubeService;
    }

    @PostMapping("/import-playlist")
    public ResponseEntity<YouTubeService.PlaylistImportResponse> importPlaylist(
            @RequestBody YouTubeService.PlaylistImportRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(youtubeService.importPlaylist(request, principal));
    }
}
