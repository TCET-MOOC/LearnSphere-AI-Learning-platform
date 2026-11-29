package com.MOOC.OnlineLearningPlatfrom.curriculum;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Feedback;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.FeedbackRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.QuestionRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.TestRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-10 (A-29; BR-28; AC-25, AC-27): course staff write the overview fields through the ownership
 * helper with server-side validation; the public course detail of a LIVE course carries the
 * overview, server-computed stats and an instructor summary, and never an e-mail, media source,
 * storage key or correct answer.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseOverviewAndPublicStatsTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private FeedbackRepository feedbackRepository;
    @Autowired private TestRepository testRepository;
    @Autowired private QuestionRepository questionRepository;

    private UserAccount teacher;
    private Course course;
    private CourseContent video;
    private CourseContent pdf;
    private CourseContent foreignVideo;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    @BeforeEach
    void setUp() {
        teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        course = new Course();
        course.setTitle("Overview W8-10");
        course.setDescription("Fixture");
        course.setTeacher(teacher);
        course.setStatus(Course.Status.LIVE);
        course.setPrice(BigDecimal.ZERO);
        course = courseRepository.save(course);
        Module m = module(course);
        video = content(m, "VIDEO", 600, 1);
        content(m, "VIDEO", 300, 2);
        pdf = content(m, "PDF", 0, 3);
        pdf.setFilePath("/api/files/secret-storage-key");
        pdf.setStorageKey("secret-storage-key");
        courseContentRepository.save(pdf);

        Course other = new Course();
        other.setTitle("Other W8-10");
        other.setTeacher(teacher);
        other.setStatus(Course.Status.LIVE);
        other = courseRepository.save(other);
        foreignVideo = content(module(other), "VIDEO", 100, 1);
    }

    private Module module(Course c) {
        Module m = new Module();
        m.setCourse(c);
        m.setTitle("Week 1");
        m.setPosition(1);
        return moduleRepository.save(m);
    }

    private CourseContent content(Module m, String type, int seconds, int pos) {
        CourseContent c = new CourseContent();
        c.setModule(m);
        c.setTitle(type + " " + pos);
        c.setContentType(type);
        c.setDurationSeconds(seconds);
        c.setPosition(pos);
        return courseContentRepository.save(c);
    }

    private MockHttpServletRequestBuilder edit(Map<String, Object> body, String email) throws Exception {
        return put("/api/teacher/courses/{id}", course.getId()).with(as(email))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private static List<String> items(int n, int length) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(("x" + i + "-").repeat(length).substring(0, length));
        return out;
    }

    // --- writes ---

    @Test
    void ownerWritesTheOverviewFields() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("subtitle", "Shortest paths from first principles");
        body.put("level", "INTERMEDIATE");
        body.put("language", "en-IN");
        body.put("learningOutcomes", List.of("Implement Dijkstra", "Prove the greedy choice"));
        body.put("requirements", List.of("Basic graphs"));
        body.put("targetAudience", List.of("Second-year students"));
        body.put("previewContentId", video.getContentId());

        mockMvc.perform(edit(body, "teacher@learnsphere.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtitle").value("Shortest paths from first principles"))
                .andExpect(jsonPath("$.level").value("INTERMEDIATE"))
                .andExpect(jsonPath("$.language").value("en-IN"))
                .andExpect(jsonPath("$.learningOutcomes", contains("Implement Dijkstra", "Prove the greedy choice")))
                .andExpect(jsonPath("$.previewContentId").value(video.getContentId()));

        Map<String, Object> clear = new LinkedHashMap<>();
        clear.put("previewContentId", null);
        mockMvc.perform(edit(clear, "teacher@learnsphere.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previewContentId").value(nullValue()))
                .andExpect(jsonPath("$.subtitle").value("Shortest paths from first principles"));
    }

    @Test
    void invalidOverviewIs400() throws Exception {
        mockMvc.perform(edit(Map.of("subtitle", "s".repeat(161)), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("learningOutcomes", items(11, 10)), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("requirements", items(1, 161)), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("targetAudience", List.of("  ")), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("language", "english!!"), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("level", "EXPERT"), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("previewContentId", foreignVideo.getContentId()), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
        mockMvc.perform(edit(Map.of("previewContentId", pdf.getContentId()), "teacher@learnsphere.com")).andExpect(status().isBadRequest());
    }

    @Test
    void nonOwnerWriteIsAnUnknownId() throws Exception {
        mockMvc.perform(edit(Map.of("subtitle", "Mine now"), "pending@learnsphere.com")).andExpect(status().isNotFound());
    }

    // --- public read ---

    @Test
    void publicDetailCarriesOverviewServerStatsAndInstructorButNoPrivateFields() throws Exception {
        for (String email : List.of("student@learnsphere.com", "external@learnsphere.com")) {
            Enrollment e = new Enrollment();
            e.setUserId(userAccountRepository.findByEmail(email).getUserId());
            e.setCourse(course);
            e.setRole("STUDENT");
            e.setEnrolledAt(LocalDateTime.now().minusDays(3));
            enrollmentRepository.save(e);
            Feedback f = new Feedback();
            f.setUser(userAccountRepository.findByEmail(email));
            f.setCourse(course);
            f.setRating((short) (email.startsWith("student") ? 4 : 5));
            f.setMessage("ok");
            feedbackRepository.save(f);
        }
        com.MOOC.OnlineLearningPlatfrom.Entity.Test quiz = new com.MOOC.OnlineLearningPlatfrom.Entity.Test();
        quiz.setTitle("Quiz");
        quiz.setCourse(course);
        quiz = testRepository.save(quiz);
        Question q = new Question();
        q.setTest(quiz);
        q.setBody("Q");
        q.setQuestionType("MCQ");
        q.setOptions(List.of("zz-correct-w810", "B"));
        q.setCorrectAnswer("zz-correct-w810");
        questionRepository.save(q);
        teacher.setHeadline("Algorithms lecturer");
        userAccountRepository.save(teacher);
        entityManager.flush();
        entityManager.clear();

        String body = mockMvc.perform(get("/api/courses/{id}", course.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.learningOutcomes").isArray())
                .andExpect(jsonPath("$.stats.enrolledCount").value(2))
                .andExpect(jsonPath("$.stats.itemCount").value(3))
                .andExpect(jsonPath("$.stats.totalVideoSeconds").value(900))
                .andExpect(jsonPath("$.stats.ratingAverage").value(4.5))
                .andExpect(jsonPath("$.stats.ratingCount").value(2))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andExpect(jsonPath("$.instructor.id").value(teacher.getUserId()))
                .andExpect(jsonPath("$.instructor.name").value(teacher.getFullName()))
                .andExpect(jsonPath("$.instructor.headline").value("Algorithms lecturer"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(teacher.getEmail()).doesNotContain("secret-storage-key")
                .doesNotContain("/api/files/").doesNotContain("zz-correct-w810").doesNotContain("filePath");
    }

    @Test
    void unratedCourseHasNoAverage() throws Exception {
        mockMvc.perform(get("/api/courses/{id}", course.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stats.ratingAverage").value(nullValue()))
                .andExpect(jsonPath("$.stats.ratingCount").value(0));
    }
}
