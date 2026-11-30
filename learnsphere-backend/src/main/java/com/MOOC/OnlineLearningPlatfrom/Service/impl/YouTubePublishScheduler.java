package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * H-02: runs the YouTube publish worker every 30 s. On unless
 * {@code app.youtube.publish.worker.enabled=false}; the test profile turns it off so tests drive
 * {@link YouTubePublishProcessor#processPending()} themselves.
 */
@Component
@ConditionalOnProperty(name = "app.youtube.publish.worker.enabled", havingValue = "true", matchIfMissing = true)
public class YouTubePublishScheduler {

    private final YouTubePublishProcessor processor;

    public YouTubePublishScheduler(YouTubePublishProcessor processor) {
        this.processor = processor;
    }

    @Scheduled(fixedDelay = 30000)
    public void run() {
        processor.processPending();
    }
}
