package com.MOOC.OnlineLearningPlatfrom.curriculum;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Feedback;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserProgress;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.FeedbackRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserProgressRepository;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-06 (spec §4 SCR-11; NFR-03): trending is ranked by real signals — enrolments in the last 30
 * days, then lesson completions in the last 30 days, then total enrolments — and each row carries
 * those counts, its real rating (none when unrated) and the label of what it is ranked by; no
 * invented score. The public snapshot is cached ≤ 60 s with an ETag and invalidated after commit
 * on enrolment and rating writes. Writes here commit for real (the invalidation is after-commit),
 * so the fixtures are removed in {@link #cleanUp()}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TrendingSnapshotTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate tx;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private FeedbackRepository feedbackRepository;
    @Autowired private UserProgressRepository userProgressRepository;

    private final List<Long> courseIds = new ArrayList<>();
    private UserAccount teacher;
    private List<UserAccount> learners;

    @BeforeEach
    void setUp() {
        teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        learners = List.of(
                userAccountRepository.findByEmail("student@learnsphere.com"),
                userAccountRepository.findByEmail("external@learnsphere.com"),
                userAccountRepository.findByEmail("pending@learnsphere.com"),
                userAccountRepository.findByEmail("admin@learnsphere.com"));
    }

    @AfterEach
    void cleanUp() {
        tx.executeWithoutResult(s -> {
            for (Long id : courseIds) {
                userProgressRepository.findAll().stream()
                        .filter(p -> p.getContent() != null && p.getContent().getModule().getCourse().getId().equals(id))
                        .forEach(userProgressRepository::delete);
                feedbackRepository.findAll().stream().filter(f -> id.equals(f.getCourseId())).forEach(feedbackRepository::delete);
                enrollmentRepository.findByCourse_Id(id).forEach(enrollmentRepository::delete);
                courseContentRepository.findByModule_Course_IdOrderByModule_PositionAscPositionAsc(id).forEach(courseContentRepository::delete);
                moduleRepository.findByCourse_Id(id).forEach(moduleRepository::delete);
                courseRepository.deleteById(id);
            }
        });
        courseIds.clear();
    }

    private Course course(String title, Course.Status status) {
        return tx.execute(s -> {
            Course c = new Course();
            c.setTitle(title);
            c.setTeacher(teacher);
            c.setStatus(status);
            c.setPrice(BigDecimal.ZERO);
            c = courseRepository.save(c);
            courseIds.add(c.getId());
            return c;
        });
    }

    private void enrol(Course course, UserAccount learner, int daysAgo) {
        tx.executeWithoutResult(s -> {
            Enrollment e = new Enrollment();
            e.setUserId(learner.getUserId());
            e.setCourse(course);
            e.setRole("STUDENT");
            e.setEnrolledAt(LocalDateTime.now().minusDays(daysAgo));
            enrollmentRepository.save(e);
        });
    }

    private void rate(Course course, UserAccount learner, int stars) {
        tx.executeWithoutResult(s -> {
            Feedback f = new Feedback();
            f.setUser(learner);
            f.setCourse(course);
            f.setRating((short) stars);
            f.setMessage("ok");
            feedbackRepository.save(f);
        });
    }

    private void complete(Course course, UserAccount learner, int daysAgo) {
        tx.executeWithoutResult(s -> {
            Module m = new Module();
            m.setCourse(course);
            m.setTitle("M");
            m.setPosition(1);
            m = moduleRepository.save(m);
            CourseContent c = new CourseContent();
            c.setModule(m);
            c.setTitle("L");
            c.setContentType("VIDEO");
            c.setPosition(1);
            c = courseContentRepository.save(c);
            UserProgress p = new UserProgress();
            p.setUserId(learner.getUserId());
            p.setContent(c);
            p.setProgressPercent(new BigDecimal("100.00"));
            p.setCompletedAt(LocalDateTime.now().minusDays(daysAgo));
            userProgressRepository.save(p);
        });
    }

    private JsonNode trending(int limit) throws Exception {
        MvcResult r = mockMvc.perform(get("/api/courses/trending").param("limit", String.valueOf(limit)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    private static JsonNode row(JsonNode list, String title) {
        for (JsonNode n : list) if (n.get("title").asText().equals(title)) return n;
        return null;
    }

    private static List<String> ours(JsonNode list, String prefix) {
        List<String> out = new ArrayList<>();
        list.forEach(n -> { if (n.get("title").asText().startsWith(prefix)) out.add(n.get("title").asText()); });
        return out;
    }

    @Test
    void rankedByRecentEnrolmentsThenCompletionsThenTotalWithRealCountsAndLabel() throws Exception {
        Course a = course("zqtr A", Course.Status.LIVE);
        Course b = course("zqtr B", Course.Status.LIVE);
        Course c = course("zqtr C", Course.Status.LIVE);
        Course d = course("zqtr D", Course.Status.LIVE);
        Course draft = course("zqtr Draft", Course.Status.DRAFT);
        enrol(a, learners.get(0), 1);
        enrol(a, learners.get(1), 2);
        enrol(b, learners.get(0), 3);
        enrol(b, learners.get(1), 90);
        enrol(b, learners.get(2), 90);
        enrol(c, learners.get(0), 4);
        complete(c, learners.get(0), 1);
        enrol(d, learners.get(0), 120);
        enrol(draft, learners.get(0), 1);
        enrol(draft, learners.get(1), 1);
        enrol(draft, learners.get(2), 1);
        rate(a, learners.get(0), 4);
        rate(a, learners.get(1), 5);

        JsonNode list = trending(20);
        assertThat(ours(list, "zqtr")).containsExactly("zqtr A", "zqtr C", "zqtr B", "zqtr D");

        JsonNode rowA = row(list, "zqtr A");
        assertThat(rowA.get("recentEnrolments").asLong()).isEqualTo(2);
        assertThat(rowA.get("enrolledCount").asLong()).isEqualTo(2);
        assertThat(rowA.get("averageRating").asDouble()).isEqualTo(4.5);
        assertThat(rowA.get("ratingCount").asLong()).isEqualTo(2);
        assertThat(rowA.get("rankedBy").asText()).isEqualTo("RECENT_ENROLMENTS_30D");
        JsonNode rowB = row(list, "zqtr B");
        assertThat(rowB.get("enrolledCount").asLong()).isEqualTo(3);
        assertThat(rowB.get("recentEnrolments").asLong()).isEqualTo(1);
        assertThat(rowB.get("averageRating").isNull()).isTrue();
        assertThat(rowB.get("ratingCount").asLong()).isZero();
        assertThat(row(list, "zqtr C").get("recentCompletions").asLong()).isEqualTo(1);
    }

    @Test
    void limitOutsideOneToTwentyIs400() throws Exception {
        mockMvc.perform(get("/api/courses/trending").param("limit", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/courses/trending").param("limit", "21")).andExpect(status().isBadRequest());
    }

    @Test
    void snapshotIsCachedWithEtagAndInvalidatedAfterEnrolmentAndRatingWrites() throws Exception {
        Course a = course("zqtc A", Course.Status.LIVE);
        enrol(a, learners.get(0), 1);

        MvcResult first = mockMvc.perform(get("/api/courses/trending").param("limit", "20"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=60, public, stale-while-revalidate=30"))
                .andReturn();
        String etag = first.getResponse().getHeader("ETag");
        assertThat(etag).isNotBlank();
        mockMvc.perform(get("/api/courses/trending").param("limit", "20").header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        enrol(a, learners.get(1), 1);
        JsonNode afterEnrol = trending(20);
        assertThat(row(afterEnrol, "zqtc A").get("enrolledCount").asLong()).isEqualTo(2);

        rate(a, learners.get(0), 3);
        JsonNode afterRating = trending(20);
        assertThat(row(afterRating, "zqtc A").get("ratingCount").asLong()).isEqualTo(1);
    }

    @Test
    void snapshotCostsAConstantNumberOfStatements() throws Exception {
        for (int i = 0; i < 12; i++) {
            Course c = course("zqts " + i, Course.Status.LIVE);
            enrol(c, learners.get(i % 4), 1);
        }
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        stats.clear();
        mockMvc.perform(get("/api/courses/trending").param("limit", "3")).andExpect(status().isOk());
        long three = stats.getPrepareStatementCount();
        stats.clear();
        mockMvc.perform(get("/api/courses/trending").param("limit", "15")).andExpect(status().isOk());
        long fifteen = stats.getPrepareStatementCount();

        assertThat(fifteen).isEqualTo(three).isLessThanOrEqualTo(5);
    }

}
