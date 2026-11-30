package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Config.DemoDataSeeder;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.YouTubeChannelConnectionRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-02: without Google OAuth credentials the YouTube connection fails closed — 503 "not configured"
 * on connect, callback and publish — and nothing simulated is stored.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {"app.youtube.oauth.client-id=", "app.youtube.oauth.client-secret="})
class YouTubeNotConfiguredTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private YouTubeChannelConnectionRepository connectionRepository;

    @Test
    @DisplayName("Connect answers 503 when no Google client is configured")
    void connectFailsClosed() throws Exception {
        mockMvc.perform(post("/api/teacher/media/youtube/connect")
                        .with(user(userDetailsService.loadUserByUsername(DemoDataSeeder.TEACHER_EMAIL))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("YouTube publishing is not configured"));
    }

    @Test
    @DisplayName("Callback answers 503 and stores no connection when no Google client is configured")
    void callbackFailsClosed() throws Exception {
        mockMvc.perform(get("/api/teacher/media/youtube/callback").param("code", "x").param("state", "1:2:3:4"))
                .andExpect(status().isServiceUnavailable());
        assertThat(connectionRepository.count()).isZero();
    }

    @Test
    @DisplayName("Publish answers 503 for the owning teacher when no Google client is configured")
    void publishFailsClosed() throws Exception {
        Long cs201 = courseRepository.findFirstByTitle(DemoDataSeeder.CS201_TITLE).orElseThrow().getId();
        CourseContent first = courseContentRepository
                .findByModule_Course_IdOrderByModule_PositionAscPositionAsc(cs201).get(0);

        mockMvc.perform(post("/api/teacher/contents/" + first.getContentId() + "/youtube-publish")
                        .with(user(userDetailsService.loadUserByUsername(DemoDataSeeder.TEACHER_EMAIL))))
                .andExpect(status().isServiceUnavailable());
    }
}
