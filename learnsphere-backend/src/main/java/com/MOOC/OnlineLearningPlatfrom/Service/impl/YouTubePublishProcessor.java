package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.MediaPublishJob;
import com.MOOC.OnlineLearningPlatfrom.Entity.YouTubeChannelConnection;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.MediaPublishJobRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.YouTubeChannelConnectionRepository;
import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient;
import com.MOOC.OnlineLearningPlatfrom.Service.StorageService;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeOAuthSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * H-02: uploads PENDING YouTube publish jobs (W2-13 created them, but nothing ever processed them).
 * Per job: claim (UPLOADING), refresh the teacher's access token, resumable-upload the stored file,
 * then COMPLETED with the YouTube id (also recorded on the content, which keeps its UPLOAD source)
 * or FAILED with Google's short reason. Each save commits on its own, so the claim is visible before
 * the long upload starts. One worker per deployment (single-instance plan, PLAN §5).
 */
@Service
public class YouTubePublishProcessor {

    private static final Logger log = LoggerFactory.getLogger(YouTubePublishProcessor.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final MediaPublishJobRepository jobRepository;
    private final YouTubeChannelConnectionRepository connectionRepository;
    private final CourseContentRepository courseContentRepository;
    private final StorageService storageService;
    private final GoogleYouTubeClient google;
    private final YouTubeTokenCipher tokenCipher;
    private final YouTubeOAuthSettings settings;

    public YouTubePublishProcessor(MediaPublishJobRepository jobRepository,
                                   YouTubeChannelConnectionRepository connectionRepository,
                                   CourseContentRepository courseContentRepository,
                                   StorageService storageService,
                                   GoogleYouTubeClient google,
                                   YouTubeTokenCipher tokenCipher,
                                   YouTubeOAuthSettings settings) {
        this.jobRepository = jobRepository;
        this.connectionRepository = connectionRepository;
        this.courseContentRepository = courseContentRepository;
        this.storageService = storageService;
        this.google = google;
        this.tokenCipher = tokenCipher;
        this.settings = settings;
    }

    /** Processes every PENDING job once; returns how many were attempted. */
    public int processPending() {
        if (!settings.isConfigured()) {
            return 0;
        }
        int attempted = 0;
        for (MediaPublishJob job : jobRepository.findByStatusOrderByCreatedAtAsc("PENDING")) {
            attempted++;
            job.setStatus("UPLOADING");
            job.setUpdatedAt(LocalDateTime.now());
            job = jobRepository.save(job);
            try {
                String videoId = upload(job);
                job.setStatus("COMPLETED");
                job.setYoutubeVideoId(videoId);
                job.setErrorMessage(null);
                courseContentRepository.findById(job.getContentId()).ifPresent(content -> {
                    content.setProviderVideoId(videoId);
                    courseContentRepository.save(content);
                });
            } catch (RuntimeException e) {
                String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                log.warn("YouTube publish job {} failed: {}", job.getJobId(), reason);
                job.setStatus("FAILED");
                job.setErrorMessage(reason.length() > MAX_ERROR_LENGTH ? reason.substring(0, MAX_ERROR_LENGTH) : reason);
            }
            job.setUpdatedAt(LocalDateTime.now());
            jobRepository.save(job);
        }
        return attempted;
    }

    private String upload(MediaPublishJob job) {
        YouTubeChannelConnection connection = connectionRepository.findByUserId(job.getTeacherId())
                .orElseThrow(() -> new IllegalStateException("The teacher's YouTube channel is no longer connected"));
        CourseContent content = courseContentRepository.findById(job.getContentId())
                .orElseThrow(() -> new IllegalStateException("The content was deleted"));
        if (content.getStorageKey() == null || content.getStorageKey().isBlank()) {
            throw new IllegalStateException("The content has no uploaded file");
        }
        String accessToken = google.refresh(tokenCipher.decrypt(connection.getEncryptedRefreshToken())).accessToken();
        String mimeType = content.getMimeType() == null || content.getMimeType().isBlank() ? "video/*" : content.getMimeType();
        return google.uploadVideo(accessToken,
                content.getTitle() == null ? "LearnSphere lesson" : content.getTitle(),
                job.getPrivacyStatus(),
                storageService.loadAsResource(content.getStorageKey()),
                mimeType);
    }
}
