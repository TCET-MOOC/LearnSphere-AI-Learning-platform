package com.MOOC.OnlineLearningPlatfrom.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * H-02: Google OAuth client for YouTube publishing. Optional integration: with no client id, secret
 * or redirect URI the connect, callback and publish endpoints answer 503 "not configured" (fail
 * closed) instead of simulating Google. Values come from {@code YOUTUBE_CLIENT_ID},
 * {@code YOUTUBE_CLIENT_SECRET} and {@code YOUTUBE_REDIRECT_URI}; there is no default secret.
 */
@Component
public class YouTubeOAuthSettings {

    public static final String SCOPES =
            "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly";

    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String authUri;
    private final String tokenUri;
    private final String apiBase;
    private final String uploadBase;

    public YouTubeOAuthSettings(@Value("${app.youtube.oauth.client-id}") String clientId,
                                @Value("${app.youtube.oauth.client-secret}") String clientSecret,
                                @Value("${app.youtube.oauth.redirect-uri}") String redirectUri,
                                @Value("${app.youtube.oauth.auth-uri}") String authUri,
                                @Value("${app.youtube.oauth.token-uri}") String tokenUri,
                                @Value("${app.youtube.api.base}") String apiBase,
                                @Value("${app.youtube.api.upload-base}") String uploadBase) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.authUri = authUri;
        this.tokenUri = tokenUri;
        this.apiBase = apiBase;
        this.uploadBase = uploadBase;
    }

    public boolean isConfigured() {
        return notBlank(clientId) && notBlank(clientSecret) && notBlank(redirectUri);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    public String clientId() { return clientId; }
    public String clientSecret() { return clientSecret; }
    public String redirectUri() { return redirectUri; }
    public String authUri() { return authUri; }
    public String tokenUri() { return tokenUri; }
    public String apiBase() { return apiBase; }
    public String uploadBase() { return uploadBase; }
}
