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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-12 (A-29; A-23; A-24; BR-28; AC-26, AC-27): the public instructor profile exists only for a
 * TEACHER who is ACTIVE and has a LIVE course; everyone else is the same 404 as an unknown id. It
 * shows public fields only (no e-mail, status, balance or learner identity), the college only for
 * an APPROVED affiliation to a VERIFIED college, and aggregates over LIVE courses. Teachers set a
 * headline (≤ 120) on PUT /api/users/me.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InstructorProfileTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManager entityManager;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private FeedbackRepository feedbackRepository;

    private UserAccount pendingTeacher;
    private UserAccount student;
    private UserAccount external;

    @BeforeEach
    void setUp() {
        pendingTeacher = userAccountRepository.findByEmail("pending@learnsphere.com");
        student = userAccountRepository.findByEmail("student@learnsphere.com");
        external = userAccountRepository.findByEmail("external@learnsphere.com");
    }

    private Course course(UserAccount teacher, String title, Course.Status status) {
        Course c = new Course();
        c.setTitle(title);
        c.setTeacher(teacher);
        c.setStatus(status);
        c.setPrice(BigDecimal.ZERO);
        return courseRepository.save(c);
    }

    private void enrol(UserAccount u, Course c) {
        Enrollment e = new Enrollment();
        e.setUserId(u.getUserId());
        e.setCourse(c);
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now().minusDays(1));
        enrollmentRepository.save(e);
    }

    private void rate(UserAccount u, Course c, int stars) {
        Feedback f = new Feedback();
        f.setUser(u);
        f.setCourse(c);
        f.setRating((short) stars);
        f.setMessage("ok");
        feedbackRepository.save(f);
    }

    private String notFound(Long id) throws Exception {
        MvcResult r = mockMvc.perform(get("/api/instructors/{id}", id)).andExpect(status().isNotFound()).andReturn();
        JsonNode b = objectMapper.readTree(r.getResponse().getContentAsString());
        return b.get("status").asText() + "|" + b.get("code").asText() + "|" + b.get("title").asText() + "|" + b.get("detail").asText();
    }

    @Test
    void ineligibleUsersAreTheSame404AsAnUnknownId() throws Exception {
        String unknown = notFound(999_999_999L);
        List<String> others = new ArrayList<>();
        others.add(notFound(student.getUserId()));                // not a teacher
        others.add(notFound(pendingTeacher.getUserId()));         // teacher with no LIVE course
        course(pendingTeacher, "zqins draft", Course.Status.DRAFT);
        entityManager.flush();
        others.add(notFound(pendingTeacher.getUserId()));         // still no LIVE course
        course(pendingTeacher, "zqins live", Course.Status.LIVE);
        pendingTeacher.setStatus(UserAccount.Status.FLAGGED);
        userAccountRepository.save(pendingTeacher);
        entityManager.flush();
        others.add(notFound(pendingTeacher.getUserId()));         // FLAGGED
        pendingTeacher.setStatus(UserAccount.Status.BLACKLISTED);
        userAccountRepository.save(pendingTeacher);
        entityManager.flush();
        others.add(notFound(pendingTeacher.getUserId()));         // BLACKLISTED
        assertThat(others).allMatch(unknown::equals);
    }

    @Test
    void profileShowsPublicFieldsAndLiveAggregatesOnly() throws Exception {
        Course a = course(pendingTeacher, "zqins Alpha", Course.Status.LIVE);
        Course b = course(pendingTeacher, "zqins Beta", Course.Status.LIVE);
        Course hidden = course(pendingTeacher, "zqins Hidden draft", Course.Status.DRAFT);
        enrol(student, a);
        enrol(student, b);
        enrol(external, a);
        enrol(external, hidden);
        rate(student, a, 4);
        rate(external, a, 2);
        pendingTeacher.setHeadline("Graph theory enthusiast");
        pendingTeacher.setBio("Teaches algorithms.");
        userAccountRepository.save(pendingTeacher);
        entityManager.flush();
        entityManager.clear();

        String body = mockMvc.perform(get("/api/instructors/{id}", pendingTeacher.getUserId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pendingTeacher.getUserId()))
                .andExpect(jsonPath("$.name").value(pendingTeacher.getFullName()))
                .andExpect(jsonPath("$.headline").value("Graph theory enthusiast"))
                .andExpect(jsonPath("$.bio").value("Teaches algorithms."))
                .andExpect(jsonPath("$.stats.liveCourses").value(2))
                .andExpect(jsonPath("$.stats.studentsTaught").value(2))
                .andExpect(jsonPath("$.stats.ratingAverage").value(3.0))
                .andExpect(jsonPath("$.stats.ratingCount").value(2))
                .andExpect(jsonPath("$.courses.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        // Pending affiliation: no college shown (A-24).
        assertThat(json.get("college").isNull()).isTrue();
        assertThat(body).doesNotContain("pending@learnsphere.com").doesNotContain("\"status\"")
                .doesNotContain("balance").doesNotContain("Hidden draft")
                .doesNotContain(student.getFullName()).doesNotContain(external.getFullName());
    }

    @Test
    void approvedAffiliationToAVerifiedCollegeShowsTheCollege() throws Exception {
        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        course(teacher, "zqins Teacher live", Course.Status.LIVE);
        entityManager.flush();

        JsonNode json = objectMapper.readTree(mockMvc.perform(get("/api/instructors/{id}", teacher.getUserId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(json.get("college").asText()).isNotBlank();
        assertThat(json.toString()).doesNotContain(teacher.getEmail());
    }

    @Test
    void teachersSetAHeadlineOnTheirProfile() throws Exception {
        var asTeacher = user(userDetailsService.loadUserByUsername("pending@learnsphere.com"));
        mockMvc.perform(put("/api/users/me").with(asTeacher).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"headline\":\"" + "h".repeat(121) + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users/me").with(asTeacher).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"headline\":\"  Algorithms lecturer  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("Algorithms lecturer"));
        mockMvc.perform(get("/api/users/me").with(asTeacher))
                .andExpect(jsonPath("$.headline").value("Algorithms lecturer"));

        mockMvc.perform(put("/api/users/me").with(user(userDetailsService.loadUserByUsername("student@learnsphere.com")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"headline\":\"Student\"}"))
                .andExpect(status().isBadRequest());
    }
}
