package com.MOOC.OnlineLearningPlatfrom.Service;

import org.springframework.core.io.Resource;

/**
 * H-02: the calls LearnSphere makes to Google for YouTube channel connection and publishing
 * (OAuth 2.0 authorization-code flow, YouTube Data API v3). The HTTP implementation is
 * {@code HttpGoogleYouTubeClient}; every URL comes from {@link YouTubeOAuthSettings}.
 */
public interface GoogleYouTubeClient {

    /** Tokens from Google's token endpoint. {@code refreshToken} is null on a refresh grant. */
    record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {}

    /** The authorising user's own channel. */
    record Channel(String id, String title) {}

    /** Exchanges an authorization code for tokens (grant_type=authorization_code). */
    Tokens exchangeCode(String code);

    /** Gets a fresh access token (grant_type=refresh_token). */
    Tokens refresh(String refreshToken);

    /** {@code GET channels?part=snippet&mine=true}: the channel the token belongs to. */
    Channel myChannel(String accessToken);

    /** Resumable upload of one video; returns the new YouTube video id. */
    String uploadVideo(String accessToken, String title, String privacyStatus, Resource media, String mimeType);

    /** Google refused or could not be reached. The message never contains a token. */
    class GoogleApiException extends RuntimeException {
        public GoogleApiException(String message) {
            super(message);
        }
    }
}
