package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Test-only stand-in for Google (H-02): only in the {@code test} profile and only on the test
 * classpath. The HTTP client itself is covered by {@link HttpGoogleYouTubeClientTests}.
 */
@Component
@Primary
@Profile("test")
public class FakeGoogleYouTubeClient implements GoogleYouTubeClient {

    public static final String CHANNEL_ID = "UCfakeChannel0001";
    public static final String CHANNEL_TITLE = "LearnSphere Test Channel";
    public static final String VIDEO_ID = "fakeVid0001";
    /** An authorization code Google refuses. */
    public static final String REFUSED_CODE = "refused-code";

    private volatile boolean failNextUpload;
    private volatile String lastUploadTitle;
    private volatile byte[] lastUploadBytes;
    private volatile String lastUploadAccessToken;

    @Override
    public Tokens exchangeCode(String code) {
        if (REFUSED_CODE.equals(code)) {
            throw new GoogleApiException("Google token endpoint returned 400");
        }
        return new Tokens("fake-access-" + code, "fake-refresh-" + code, 3600);
    }

    @Override
    public Tokens refresh(String refreshToken) {
        return new Tokens("fake-access-refreshed-from-" + refreshToken, null, 3600);
    }

    @Override
    public Channel myChannel(String accessToken) {
        return new Channel(CHANNEL_ID, CHANNEL_TITLE);
    }

    @Override
    public String uploadVideo(String accessToken, String title, String privacyStatus, Resource media, String mimeType) {
        if (failNextUpload) {
            failNextUpload = false;
            throw new GoogleApiException("YouTube upload returned 403 quotaExceeded");
        }
        try {
            lastUploadBytes = media.getContentAsByteArray();
        } catch (IOException e) {
            throw new GoogleApiException("could not read media");
        }
        lastUploadTitle = title;
        lastUploadAccessToken = accessToken;
        return VIDEO_ID;
    }

    public void failNextUpload() { this.failNextUpload = true; }
    public String lastUploadTitle() { return lastUploadTitle; }
    public byte[] lastUploadBytes() { return lastUploadBytes; }
    public String lastUploadAccessToken() { return lastUploadAccessToken; }
    public void reset() {
        failNextUpload = false;
        lastUploadTitle = null;
        lastUploadBytes = null;
        lastUploadAccessToken = null;
    }
}
