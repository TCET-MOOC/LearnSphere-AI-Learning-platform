package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;

import java.util.Collections;
import java.util.List;

public interface YouTubeService {

    record PlaylistImportRequest(
            String playlistUrl,
            Long courseId,
            Long moduleId
    ) {}

    record ImportedContentDto(
            Long contentId,
            Long moduleId,
            String title,
            String contentType,
            String filePath,
            Integer durationSeconds,
            Integer position
    ) {}

    /** One video. {@code durationSeconds} is 0 when YouTube does not report it (never estimated). */
    record YouTubeLectureItem(
            String videoId,
            String title,
            String description,
            String videoUrl,
            String thumbnailUrl,
            int durationSeconds,
            int orderIndex
    ) {}

    /**
     * W8-04: {@code skippedVideoIds} lists videos not imported because the course already has them
     * or they repeat within the playlist.
     */
    record PlaylistImportResponse(
            String playlistId,
            String playlistTitle,
            String channelTitle,
            List<YouTubeLectureItem> lectures,
            int totalLectures,
            List<ImportedContentDto> importedContents,
            List<String> skippedVideoIds
    ) {
        public PlaylistImportResponse(
                String playlistId,
                String playlistTitle,
                String channelTitle,
                List<YouTubeLectureItem> lectures,
                int totalLectures
        ) {
            this(playlistId, playlistTitle, channelTitle, lectures, totalLectures, Collections.emptyList(), Collections.emptyList());
        }
    }

    /** Fetches a playlist or single video (preview only); fails with a clear error, never invents lectures. */
    PlaylistImportResponse importPlaylist(String playlistUrlOrId);

    /** Imports a playlist or video into canonical Module/CourseContent under an owned course when courseId is set. */
    PlaylistImportResponse importPlaylist(PlaylistImportRequest request, CustomUserDetails principal);
}
