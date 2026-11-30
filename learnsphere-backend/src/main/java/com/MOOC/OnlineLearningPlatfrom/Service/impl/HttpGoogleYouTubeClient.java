package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeOAuthSettings;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.Map;

/**
 * H-02: Google OAuth 2.0 (authorization-code and refresh grants) and YouTube Data API v3
 * ({@code channels.list mine=true}, resumable {@code videos.insert}) over HTTP. Every URL comes from
 * {@link YouTubeOAuthSettings}. Failures become {@link GoogleApiException} carrying only the step
 * and the HTTP status: never a token, code or client secret.
 */
@Component
public class HttpGoogleYouTubeClient implements GoogleYouTubeClient {

    private final RestClient restClient;
    private final YouTubeOAuthSettings settings;

    public HttpGoogleYouTubeClient(RestClient.Builder restClientBuilder, YouTubeOAuthSettings settings) {
        this.restClient = restClientBuilder.build();
        this.settings = settings;
    }

    @Override
    public Tokens exchangeCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        form.add("redirect_uri", settings.redirectUri());
        return tokens(postForm(form, "token exchange"));
    }

    @Override
    public Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        return tokens(postForm(form, "token refresh"));
    }

    @Override
    public Channel myChannel(String accessToken) {
        JsonNode body = call("channel lookup", () -> restClient.get()
                .uri(settings.apiBase() + "/channels?part=snippet&mine=true")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(JsonNode.class));
        JsonNode first = body == null ? null : body.path("items").path(0);
        if (first == null || first.isMissingNode() || first.path("id").asText("").isBlank()) {
            throw new GoogleApiException("The Google account has no YouTube channel");
        }
        return new Channel(first.path("id").asText(), first.path("snippet").path("title").asText(""));
    }

    @Override
    public String uploadVideo(String accessToken, String title, String privacyStatus, Resource media, String mimeType) {
        ResponseEntity<Void> session = call("upload start", () -> restClient.post()
                .uri(settings.uploadBase() + "/videos?uploadType=resumable&part=snippet,status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header("X-Upload-Content-Type", mimeType)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("snippet", Map.of("title", title), "status", Map.of("privacyStatus", privacyStatus)))
                .retrieve()
                .toBodilessEntity());
        URI location = session.getHeaders().getLocation();
        if (location == null) {
            throw new GoogleApiException("YouTube upload start returned no session URL");
        }
        JsonNode video = call("upload", () -> restClient.put()
                .uri(location)
                .contentType(MediaType.parseMediaType(mimeType))
                .body(media)
                .retrieve()
                .body(JsonNode.class));
        String id = video == null ? "" : video.path("id").asText("");
        if (id.isBlank()) {
            throw new GoogleApiException("YouTube upload returned no video id");
        }
        return id;
    }

    private JsonNode postForm(MultiValueMap<String, String> form, String step) {
        return call(step, () -> restClient.post()
                .uri(settings.tokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class));
    }

    private static Tokens tokens(JsonNode body) {
        String accessToken = body == null ? "" : body.path("access_token").asText("");
        if (accessToken.isBlank()) {
            throw new GoogleApiException("Google token endpoint returned no access token");
        }
        JsonNode refresh = body.get("refresh_token");
        return new Tokens(accessToken,
                refresh == null || refresh.isNull() ? null : refresh.asText(),
                body.path("expires_in").asLong(0));
    }

    private static <T> T call(String step, java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            throw new GoogleApiException("Google " + step + " returned " + e.getStatusCode().value()
                    + reason(e.getResponseBodyAsString()));
        } catch (RestClientException e) {
            throw new GoogleApiException("Google " + step + " failed: unreachable");
        }
    }

    /** Google's short error reason (e.g. {@code invalid_grant}, {@code quotaExceeded}), nothing else. */
    private static String reason(String body) {
        if (body == null) {
            return "";
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\"(?:error|reason)\"\\s*:\\s*\"([A-Za-z_]{1,64})\"").matcher(body);
        return m.find() ? " (" + m.group(1) + ")" : "";
    }
}
