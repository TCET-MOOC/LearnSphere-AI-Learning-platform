package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-13 (A-29; BR-26, BR-28; AC-28): a playback descriptor is issued without enrolment only for the
 * course's current preview item while the course is LIVE, with the usual expiry (≤ 5 min) and
 * {@code private, no-store}. Every other item still needs enrolment; changing the preview takes
 * effect on the next request; enrolled learners are unaffected.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PreviewPlaybackTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;

    private Course course;
    private CourseContent preview;
    private CourseContent other;
    private CourseContent uploaded;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    @BeforeEach
    void setUp() {
        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        course = new Course();
        course.setTitle("Preview W8-13");
        course.setTeacher(teacher);
        course.setStatus(Course.Status.LIVE);
        course.setPrice(new BigDecimal("499.00"));
        course = courseRepository.save(course);
        Module m = new Module();
        m.setCourse(course);
        m.setTitle("Week 1");
        m.setPosition(1);
        m = moduleRepository.save(m);
        preview = video(m, "Preview", "YOUTUBE", 1);
        other = video(m, "Members only", "YOUTUBE", 2);
        uploaded = video(m, "Uploaded", "UPLOAD", 3);
        course.setPreviewContentId(preview.getContentId());
        courseRepository.save(course);
    }

    private CourseContent video(Module m, String title, String source, int pos) {
        CourseContent c = new CourseContent();
        c.setModule(m);
        c.setTitle(title);
        c.setContentType("VIDEO");
        c.setPosition(pos);
        c.setSourceType(source);
        if ("YOUTUBE".equals(source)) c.setProviderVideoId("vid" + pos + "aaaaaaa".substring(0, 8 - String.valueOf(pos).length()));
        else c.setStorageKey("key-w813-" + pos);
        return courseContentRepository.save(c);
    }

    @Test
    void anonymousVisitorGetsThePreviewDescriptorOnly() throws Exception {
        mockMvc.perform(get("/api/contents/{id}/playback", preview.getContentId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(jsonPath("$.sourceType").value("YOUTUBE"));

        mockMvc.perform(get("/api/contents/{id}/playback", other.getContentId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadedPreviewExpiresWithinFiveMinutes() throws Exception {
        course.setPreviewContentId(uploaded.getContentId());
        courseRepository.save(course);

        String body = mockMvc.perform(get("/api/contents/{id}/playback", uploaded.getContentId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andReturn().getResponse().getContentAsString();
        Instant expires = Instant.parse(objectMapper.readTree(body).get("expiresAt").asText());
        assertThat(expires).isBefore(Instant.now().plusSeconds(301));
        assertThat(body).doesNotContain("key-w813");
    }

    @Test
    void previewOfANonLiveCourseIsNotFound() throws Exception {
        course.setStatus(Course.Status.DRAFT);
        courseRepository.save(course);
        mockMvc.perform(get("/api/contents/{id}/playback", preview.getContentId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void changingThePreviewTakesEffectOnTheNextRequest() throws Exception {
        mockMvc.perform(put("/api/teacher/courses/{id}", course.getId()).with(as("teacher@learnsphere.com"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"previewContentId\":" + other.getContentId() + "}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/contents/{id}/playback", preview.getContentId())).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/contents/{id}/playback", other.getContentId())).andExpect(status().isOk());
        mockMvc.perform(get("/api/contents/{id}/playback", preview.getContentId()).with(as("external@learnsphere.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void enrolledLearnersAreUnaffected() throws Exception {
        Enrollment e = new Enrollment();
        e.setUserId(userAccountRepository.findByEmail("student@learnsphere.com").getUserId());
        e.setCourse(course);
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now());
        enrollmentRepository.save(e);

        mockMvc.perform(get("/api/contents/{id}/playback", other.getContentId()).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"));
        mockMvc.perform(get("/api/contents/{id}/playback", other.getContentId()).with(as("external@learnsphere.com")))
                .andExpect(status().isNotFound());
    }
}
