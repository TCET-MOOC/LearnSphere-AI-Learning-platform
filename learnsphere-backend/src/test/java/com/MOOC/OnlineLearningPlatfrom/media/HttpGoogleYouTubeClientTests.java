package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient;
import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient.GoogleApiException;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeOAuthSettings;
import com.MOOC.OnlineLearningPlatfrom.Service.impl.HttpGoogleYouTubeClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * H-02: the real Google calls (OAuth token endpoint, YouTube Data API v3) — request shape and
 * response parsing — against a mock HTTP server. No network.
 */
class HttpGoogleYouTubeClientTests {

    private static final String TOKEN_URI = "https://oauth.test/token";
    private static final String API = "https://api.test/youtube/v3";
    private static final String UPLOAD = "https://api.test/upload/youtube/v3";

    private MockRestServiceServer server;
    private GoogleYouTubeClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        YouTubeOAuthSettings settings = new YouTubeOAuthSettings("cid.apps.googleusercontent.com", "csecret",
                "https://app.test/api/teacher/media/youtube/callback", "https://oauth.test/auth", TOKEN_URI, API, UPLOAD);
        client = new HttpGoogleYouTubeClient(builder, settings);
    }

    @Test
    void exchangeCodePostsTheAuthorizationCodeGrantAndParsesTokens() {
        server.expect(requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.startsWith(MediaType.APPLICATION_FORM_URLENCODED_VALUE)))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "grant_type", "authorization_code",
                        "code", "auth-code-1",
                        "client_id", "cid.apps.googleusercontent.com",
                        "client_secret", "csecret",
                        "redirect_uri", "https://app.test/api/teacher/media/youtube/callback")))
                .andRespond(withSuccess("{\"access_token\":\"at-1\",\"refresh_token\":\"rt-1\",\"expires_in\":3599,\"token_type\":\"Bearer\"}",
                        MediaType.APPLICATION_JSON));

        GoogleYouTubeClient.Tokens tokens = client.exchangeCode("auth-code-1");

        assertThat(tokens).isEqualTo(new GoogleYouTubeClient.Tokens("at-1", "rt-1", 3599));
        server.verify();
    }

    @Test
    void refreshPostsTheRefreshTokenGrant() {
        server.expect(requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "grant_type", "refresh_token", "refresh_token", "rt-1",
                        "client_id", "cid.apps.googleusercontent.com", "client_secret", "csecret")))
                .andRespond(withSuccess("{\"access_token\":\"at-2\",\"expires_in\":3599}", MediaType.APPLICATION_JSON));

        assertThat(client.refresh("rt-1")).isEqualTo(new GoogleYouTubeClient.Tokens("at-2", null, 3599));
        server.verify();
    }

    @Test
    void myChannelReadsTheAuthorisedUsersChannel() {
        server.expect(requestTo(API + "/channels?part=snippet&mine=true"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer at-1"))
                .andRespond(withSuccess("{\"items\":[{\"id\":\"UCreal123\",\"snippet\":{\"title\":\"Prof. Sharma\"}}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.myChannel("at-1")).isEqualTo(new GoogleYouTubeClient.Channel("UCreal123", "Prof. Sharma"));
        server.verify();
    }

    @Test
    void myChannelWithoutAChannelIsRefused() {
        server.expect(requestTo(API + "/channels?part=snippet&mine=true"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.myChannel("at-1"))
                .isInstanceOf(GoogleApiException.class)
                .hasMessageContaining("no YouTube channel");
    }

    @Test
    void uploadStartsAResumableSessionThenSendsTheBytes() {
        String session = "https://api.test/upload/session/abc";
        server.expect(requestTo(UPLOAD + "/videos?uploadType=resumable&part=snippet,status"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer at-1"))
                .andExpect(header("X-Upload-Content-Type", "video/mp4"))
                .andExpect(content().json("{\"snippet\":{\"title\":\"Lecture 1\"},\"status\":{\"privacyStatus\":\"unlisted\"}}"))
                .andRespond(withStatus(HttpStatus.OK).location(URI.create(session)));
        server.expect(requestTo(session))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, "video/mp4"))
                .andExpect(content().bytes(new byte[]{1, 2, 3}))
                .andRespond(withSuccess("{\"id\":\"vid12345678\"}", MediaType.APPLICATION_JSON));

        String videoId = client.uploadVideo("at-1", "Lecture 1", "unlisted", new ByteArrayResource(new byte[]{1, 2, 3}), "video/mp4");

        assertThat(videoId).isEqualTo("vid12345678");
        server.verify();
    }

    @Test
    void googleErrorsBecomeGoogleApiExceptionsWithoutTokens() {
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> client.exchangeCode("used-code"))
                .isInstanceOf(GoogleApiException.class)
                .hasMessageContaining("400")
                .hasMessageNotContaining("csecret")
                .hasMessageNotContaining("used-code");
    }
}
