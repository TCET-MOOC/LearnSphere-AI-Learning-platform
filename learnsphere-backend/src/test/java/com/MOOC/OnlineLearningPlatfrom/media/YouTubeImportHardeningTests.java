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
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeCatalogClient;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeCatalogClient.YouTubeFetchException;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeService.YouTubeLectureItem;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-04 (A-05; spec §6): YouTube import writes canonical YOUTUBE content, skips videos the course
 * already has, and fails with a clear problem+json error instead of inventing lectures (decided with
 * the user 2026-11-29). Transcripts are teacher-provided and stored per content item; the old
 * hard-coded transcript endpoint and the {@code /api/youtube/**} aliases are retired.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class YouTubeImportHardeningTests extends PostgresIntegrationTest {

    private static final String IMPORT = "/api/teacher/youtube/import-playlist";
    private static final String PLAYLIST = "https://www.youtube.com/playlist?list=PLabc";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;

    @MockBean private YouTubeCatalogClient catalog;

    private Course course;
    private Module module;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    private static YouTubeLectureItem item(String id, String title, int seconds, int order) {
        return new YouTubeLectureItem(id, title, "", "https://www.youtube.com/watch?v=" + id,
                "https://img.youtube.com/vi/" + id + "/hqdefault.jpg", seconds, order);
    }

    @BeforeEach
    void setUp() {
        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        course = new Course();
        course.setTitle("Imports W8-04");
        course.setTeacher(teacher);
        course.setPrice(BigDecimal.ZERO);
        course.setStatus(Course.Status.LIVE);
        course = courseRepository.save(course);

        module = new Module();
        module.setCourse(course);
        module.setTitle("Week 1");
        module.setPosition(1);
        module = moduleRepository.save(module);
    }

    private MockHttpServletRequestBuilder importInto(String url) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("playlistUrl", url);
        body.put("courseId", course.getId());
        return post(IMPORT).with(as("teacher@learnsphere.com"))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private List<CourseContent> courseContents() {
        return courseContentRepository.findByModule_Course_IdOrderByModule_PositionAscPositionAsc(course.getId());
    }

    // --- canonical content ---

    @Test
    void importWritesCanonicalYouTubeContentWithRealDurations() throws Exception {
        when(catalog.fetchPlaylist("PLabc")).thenReturn(List.of(
                item("aaaaaaaaaaa", "Intro", 0, 1), item("bbbbbbbbbbb", "Heaps", 754, 2)));

        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedContents", hasSize(2)))
                .andExpect(jsonPath("$.skippedVideoIds", hasSize(0)));

        List<CourseContent> contents = courseContents();
        assertThat(contents).extracting(CourseContent::getSourceType).containsOnly("YOUTUBE");
        assertThat(contents).extracting(CourseContent::getProviderVideoId).containsExactly("aaaaaaaaaaa", "bbbbbbbbbbb");
        assertThat(contents).extracting(CourseContent::getDurationSeconds).containsExactly(0, 754);
        assertThat(contents).extracting(CourseContent::getPosition).containsExactly(1, 2);
    }

    // --- duplicate detection ---

    @Test
    void videosAlreadyInTheCourseOrRepeatedInThePlaylistAreSkipped() throws Exception {
        Module other = new Module();
        other.setCourse(course);
        other.setTitle("Week 2");
        other.setPosition(2);
        other = moduleRepository.save(other);
        CourseContent existing = new CourseContent();
        existing.setModule(other);
        existing.setContentType("VIDEO");
        existing.setTitle("Already here");
        existing.setSourceType("YOUTUBE");
        existing.setProviderVideoId("aaaaaaaaaaa");
        existing.setPosition(1);
        courseContentRepository.save(existing);

        when(catalog.fetchPlaylist("PLabc")).thenReturn(List.of(
                item("aaaaaaaaaaa", "Intro", 0, 1), item("bbbbbbbbbbb", "Heaps", 754, 2),
                item("bbbbbbbbbbb", "Heaps again", 754, 3), item("ccccccccccc", "Graphs", 0, 4)));

        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedContents", hasSize(2)))
                .andExpect(jsonPath("$.skippedVideoIds", containsInAnyOrder("aaaaaaaaaaa", "bbbbbbbbbbb")));

        assertThat(courseContents()).extracting(CourseContent::getProviderVideoId)
                .containsExactlyInAnyOrder("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc");
    }

    @Test
    void reimportingTheSamePlaylistAddsNothing() throws Exception {
        when(catalog.fetchPlaylist("PLabc")).thenReturn(List.of(item("aaaaaaaaaaa", "Intro", 0, 1)));
        mockMvc.perform(importInto(PLAYLIST)).andExpect(status().isOk());

        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedContents", hasSize(0)))
                .andExpect(jsonPath("$.skippedVideoIds", hasSize(1)));
        assertThat(courseContents()).hasSize(1);
    }

    // --- errors instead of invented lectures ---

    @Test
    void upstreamFailureIs502AndImportsNothing() throws Exception {
        when(catalog.fetchPlaylist("PLabc")).thenThrow(new YouTubeFetchException(YouTubeFetchException.Reason.UNAVAILABLE));
        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UPSTREAM_UNAVAILABLE"));
        assertThat(courseContents()).isEmpty();
    }

    @Test
    void quotaExhaustionIs429() throws Exception {
        when(catalog.fetchPlaylist("PLabc")).thenThrow(new YouTubeFetchException(YouTubeFetchException.Reason.QUOTA));
        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("QUOTA_EXCEEDED"));
        assertThat(courseContents()).isEmpty();
    }

    @Test
    void emptyOrPrivatePlaylistIs422AndNothingIsInvented() throws Exception {
        when(catalog.fetchPlaylist("PLabc")).thenReturn(List.of());
        mockMvc.perform(importInto(PLAYLIST))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNPROCESSABLE"));
        assertThat(courseContents()).isEmpty();
    }

    // --- retired surfaces ---

    @Test
    void legacyAliasesAndTheHardCodedTranscriptAreGone() throws Exception {
        mockMvc.perform(post("/api/youtube/import-playlist").with(as("teacher@learnsphere.com"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playlistUrl\":\"" + PLAYLIST + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/youtube/transcript/aaaaaaaaaaa").with(as("teacher@learnsphere.com")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/teacher/youtube/transcript/aaaaaaaaaaa").with(as("teacher@learnsphere.com")))
                .andExpect(status().isNotFound());
    }

    // --- teacher-provided transcripts ---

    private CourseContent lesson() {
        CourseContent c = new CourseContent();
        c.setModule(module);
        c.setContentType("VIDEO");
        c.setTitle("Heaps");
        c.setSourceType("YOUTUBE");
        c.setProviderVideoId("bbbbbbbbbbb");
        c.setPosition(1);
        return courseContentRepository.save(c);
    }

    private MockHttpServletRequestBuilder putTranscript(Long contentId, String text, String email) throws Exception {
        return put("/api/teacher/contents/{id}/transcript", contentId).with(as(email))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("transcript", text)));
    }

    @Test
    void teacherStoresATranscriptAndAnEnrolledStudentReadsIt() throws Exception {
        CourseContent lesson = lesson();
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        Enrollment e = new Enrollment();
        e.setUserId(student.getUserId());
        e.setCourse(course);
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now().minusDays(1));
        enrollmentRepository.save(e);

        mockMvc.perform(get("/api/contents/{id}/transcript", lesson.getContentId()).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));

        mockMvc.perform(putTranscript(lesson.getContentId(), "Heaps keep the minimum on top.", "teacher@learnsphere.com"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"));
        mockMvc.perform(putTranscript(lesson.getContentId(), "Heaps keep the minimum at the root.", "teacher@learnsphere.com"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/contents/{id}/transcript", lesson.getContentId()).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.transcript").value("Heaps keep the minimum at the root."));
    }

    @Test
    void transcriptWritesAreOwnerOnlyAndBounded() throws Exception {
        CourseContent lesson = lesson();
        mockMvc.perform(putTranscript(lesson.getContentId(), "Mine now", "pending@learnsphere.com"))
                .andExpect(status().isNotFound());
        mockMvc.perform(putTranscript(lesson.getContentId(), "   ", "teacher@learnsphere.com"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(putTranscript(lesson.getContentId(), "a".repeat(100_001), "teacher@learnsphere.com"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void studentsOutsideTheCourseCannotReadTranscripts() throws Exception {
        CourseContent lesson = lesson();
        mockMvc.perform(putTranscript(lesson.getContentId(), "Secret notes", "teacher@learnsphere.com"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/contents/{id}/transcript", lesson.getContentId()).with(as("external@learnsphere.com")))
                .andExpect(status().isNotFound());
    }
}
