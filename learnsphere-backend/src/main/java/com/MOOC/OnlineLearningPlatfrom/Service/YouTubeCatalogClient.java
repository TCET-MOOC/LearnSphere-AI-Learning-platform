package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeService.YouTubeLectureItem;

import java.util.List;

/**
 * W8-04: the only place that talks to YouTube for playlist/video metadata. It returns real items
 * or throws {@link YouTubeFetchException}; it never invents lectures. An empty list means the
 * playlist has no public items (or does not exist).
 */
public interface YouTubeCatalogClient {

    List<YouTubeLectureItem> fetchPlaylist(String playlistId);

    YouTubeLectureItem fetchVideo(String videoId);

    class YouTubeFetchException extends RuntimeException {
        public enum Reason { UNAVAILABLE, QUOTA, NOT_FOUND }

        private final Reason reason;

        public YouTubeFetchException(Reason reason) {
            super("YouTube fetch failed: " + reason);
            this.reason = reason;
        }

        public Reason reason() {
            return reason;
        }
    }
}
