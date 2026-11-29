package com.MOOC.OnlineLearningPlatfrom.curriculum;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Feedback;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.FeedbackRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-12 (AC-29): the public instructor profile is cached (ETag/304) and invalidated after commit by
 * the teacher's profile update, publish/archive, enrolments and reviews. Writes commit for real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InstructorProfileCacheTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate tx;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private FeedbackRepository feedbackRepository;

    private final List<Long> courseIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        tx.executeWithoutResult(s -> {
            for (Long id : courseIds) {
                feedbackRepository.findAll().stream().filter(f -> id.equals(f.getCourseId())).forEach(feedbackRepository::delete);
                enrollmentRepository.findByCourse_Id(id).forEach(enrollmentRepository::delete);
                courseRepository.deleteById(id);
            }
            UserAccount t = userAccountRepository.findByEmail("pending@learnsphere.com");
            t.setHeadline(null);
            userAccountRepository.save(t);
        });
    }

    private Long liveCourse(UserAccount teacher, String title) {
        Long id = tx.execute(s -> {
            Course c = new Course();
            c.setTitle(title);
            c.setTeacher(teacher);
            c.setStatus(Course.Status.LIVE);
            c.setPrice(BigDecimal.ZERO);
            return courseRepository.save(c).getId();
        });
        courseIds.add(id);
        return id;
    }

    private JsonNode profile(Long id) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/instructors/{id}", id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void profileIsInvalidatedAfterCommitByEachRelevantWrite() throws Exception {
        UserAccount teacher = userAccountRepository.findByEmail("pending@learnsphere.com");
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        Long a = liveCourse(teacher, "zqic A");
        Long b = liveCourse(teacher, "zqic B");

        String etag = mockMvc.perform(get("/api/instructors/{id}", teacher.getUserId())).andExpect(status().isOk())
                .andReturn().getResponse().getHeader("ETag");
        mockMvc.perform(get("/api/instructors/{id}", teacher.getUserId()).header("If-None-Match", etag))
                .andExpect(status().isNotModified());
        assertThat(profile(teacher.getUserId()).get("stats").get("studentsTaught").asLong()).isZero();

        tx.executeWithoutResult(s -> {
            Enrollment e = new Enrollment();
            e.setUserId(student.getUserId());
            e.setCourse(courseRepository.findById(a).orElseThrow());
            e.setRole("STUDENT");
            e.setEnrolledAt(LocalDateTime.now());
            enrollmentRepository.save(e);
        });
        assertThat(profile(teacher.getUserId()).get("stats").get("studentsTaught").asLong()).isEqualTo(1);

        tx.executeWithoutResult(s -> {
            Feedback f = new Feedback();
            f.setUser(student);
            f.setCourse(courseRepository.findById(a).orElseThrow());
            f.setRating((short) 5);
            f.setMessage("great");
            feedbackRepository.save(f);
        });
        assertThat(profile(teacher.getUserId()).get("stats").get("ratingCount").asLong()).isEqualTo(1);

        mockMvc.perform(put("/api/users/me").with(user(userDetailsService.loadUserByUsername("pending@learnsphere.com")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"headline\":\"Fresh headline\"}"))
                .andExpect(status().isOk());
        assertThat(profile(teacher.getUserId()).get("headline").asText()).isEqualTo("Fresh headline");

        tx.executeWithoutResult(s -> {
            Course c = courseRepository.findById(b).orElseThrow();
            c.setStatus(Course.Status.ARCHIVED);
            courseRepository.save(c);
        });
        assertThat(profile(teacher.getUserId()).get("stats").get("liveCourses").asLong()).isEqualTo(1);
    }
}
