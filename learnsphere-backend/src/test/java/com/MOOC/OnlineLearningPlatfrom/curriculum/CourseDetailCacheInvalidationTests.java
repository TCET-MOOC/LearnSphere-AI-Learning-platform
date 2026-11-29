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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-10 (AC-29; NFR-03): the public course detail is cached, and invalidated after commit when the
 * course is edited, someone enrols, or a review is written. Writes commit for real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CourseDetailCacheInvalidationTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate tx;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private FeedbackRepository feedbackRepository;

    private Long courseId;

    @AfterEach
    void cleanUp() {
        if (courseId == null) return;
        tx.executeWithoutResult(s -> {
            feedbackRepository.findAll().stream().filter(f -> courseId.equals(f.getCourseId())).forEach(feedbackRepository::delete);
            enrollmentRepository.findByCourse_Id(courseId).forEach(enrollmentRepository::delete);
            courseRepository.deleteById(courseId);
        });
    }

    private JsonNode detail() throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void detailIsInvalidatedAfterCommitOnEditEnrolmentAndReview() throws Exception {
        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        courseId = tx.execute(s -> {
            Course c = new Course();
            c.setTitle("Cache W8-10");
            c.setTeacher(teacher);
            c.setStatus(Course.Status.LIVE);
            c.setPrice(BigDecimal.ZERO);
            return courseRepository.save(c).getId();
        });

        assertThat(detail().get("stats").get("enrolledCount").asLong()).isZero();
        assertThat(detail().get("stats").get("enrolledCount").asLong()).isZero(); // served from cache

        tx.executeWithoutResult(s -> {
            Enrollment e = new Enrollment();
            e.setUserId(student.getUserId());
            e.setCourse(courseRepository.findById(courseId).orElseThrow());
            e.setRole("STUDENT");
            e.setEnrolledAt(LocalDateTime.now());
            enrollmentRepository.save(e);
        });
        assertThat(detail().get("stats").get("enrolledCount").asLong()).isEqualTo(1);

        tx.executeWithoutResult(s -> {
            Feedback f = new Feedback();
            f.setUser(student);
            f.setCourse(courseRepository.findById(courseId).orElseThrow());
            f.setRating((short) 5);
            f.setMessage("great");
            feedbackRepository.save(f);
        });
        assertThat(detail().get("stats").get("ratingCount").asLong()).isEqualTo(1);

        mockMvc.perform(put("/api/teacher/courses/{id}", courseId)
                        .with(user(userDetailsService.loadUserByUsername("teacher@learnsphere.com")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subtitle\":\"Now with a subtitle\"}"))
                .andExpect(status().isOk());
        assertThat(detail().get("subtitle").asText()).isEqualTo("Now with a subtitle");
    }
}
