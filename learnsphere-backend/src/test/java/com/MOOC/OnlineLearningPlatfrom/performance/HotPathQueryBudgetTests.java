package com.MOOC.OnlineLearningPlatfrom.performance;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Lecture;
import com.MOOC.OnlineLearningPlatfrom.Entity.LiveSession;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.Role;
import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserRole;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.LectureRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.LiveSessionRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.QuestionRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.RoleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.TestRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserRoleRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-03 (NFR-02): the student hot paths cost a constant number of SQL statements, whatever the size
 * of the data (no N+1), and stay inside a small absolute budget. Each case builds a small and a large
 * fixture for two fresh students and compares Hibernate's prepared-statement count per request.
 * Not {@code @Transactional}: every request runs with its own persistence context, as in production.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HotPathQueryBudgetTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRoleRepository userRoleRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private LectureRepository lectureRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private LiveSessionRepository liveSessionRepository;
    @Autowired private TestRepository testRepository;
    @Autowired private QuestionRepository questionRepository;

    /** Absolute ceiling per hot-path request (statements), on top of "constant in N". */
    private static final long BUDGET = 15;

    private record Fixture(UserAccount student, Course course, Lecture firstLecture) {}

    private UserAccount teacher() {
        return userAccountRepository.findByEmail("teacher@learnsphere.com");
    }

    private UserAccount newStudent() {
        UserAccount u = new UserAccount();
        u.setEmail("qb-" + UUID.randomUUID() + "@learnsphere.test");
        u.setFullName("Budget Student");
        u.setPassword("x");
        u.setStatus(UserAccount.Status.ACTIVE);
        u = userAccountRepository.save(u);
        Role student = roleRepository.findByName("STUDENT");
        UserRole ur = new UserRole();
        ur.setUser(u);
        ur.setRole(student);
        userRoleRepository.save(ur);
        return u;
    }

    /** A LIVE course with {@code lessons} lectures, each with its canonical content item. */
    private Course course(int lessons) {
        Course c = new Course();
        c.setTitle("qb course " + UUID.randomUUID());
        c.setPrice(BigDecimal.ZERO);
        c.setTeacher(teacher());
        c.setStatus(Course.Status.LIVE);
        c = courseRepository.save(c);
        Module m = new Module();
        m.setCourse(c);
        m.setTitle("Lectures");
        m.setPosition(1);
        m = moduleRepository.save(m);
        for (int i = 1; i <= lessons; i++) {
            Lecture l = new Lecture();
            l.setCourse(c);
            l.setNumber(i);
            l.setTitle("Lesson " + i);
            l.setDuration(600);
            l.setVideoUrl("https://www.youtube-nocookie.com/embed/3JZ_D3ELwOQ");
            l.setStatus(Lecture.Status.PUBLISHED);
            l = lectureRepository.save(l);
            CourseContent content = new CourseContent();
            content.setModule(m);
            content.setContentType("VIDEO");
            content.setTitle("Lesson " + i);
            content.setPosition(i);
            content.setSourceType("YOUTUBE");
            content.setProviderVideoId("3JZ_D3ELwOQ");
            content.setLegacyLectureId(l.getId());
            courseContentRepository.save(content);
        }
        return c;
    }

    private void enrol(UserAccount student, Course course) {
        Enrollment e = new Enrollment();
        e.setCourse(course);
        e.setUserId(student.getUserId());
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now());
        enrollmentRepository.save(e);
    }

    private Fixture fixture(int courses, int lessons, int liveSessions, int quizzes) {
        UserAccount student = newStudent();
        Course first = null;
        for (int i = 0; i < courses; i++) {
            Course c = course(lessons);
            enrol(student, c);
            if (first == null) first = c;
        }
        for (int i = 0; i < liveSessions; i++) {
            LiveSession s = new LiveSession();
            s.setCourse(first);
            s.setTeacher(teacher());
            s.setTitle("qb live " + i);
            s.setScheduledAt(LocalDateTime.now().plusDays(1 + i));
            s.setStatus(LiveSession.Status.SCHEDULED);
            liveSessionRepository.save(s);
        }
        Lecture firstLecture = lectureRepository.findByCourse_IdOrderByNumberAsc(first.getId()).get(0);
        for (int i = 0; i < quizzes; i++) {
            Test t = new Test();
            t.setCourse(first);
            t.setLecture(firstLecture);
            t.setTitle("qb quiz " + i);
            t.setDurationMinutes(10);
            t = testRepository.save(t);
            for (int q = 0; q < 3; q++) {
                Question question = new Question();
                question.setTest(t);
                question.setBody("Q" + q);
                question.setQuestionType("MCQ");
                question.setCorrectAnswer("A");
                question.setMarks(BigDecimal.ONE);
                questionRepository.save(question);
            }
        }
        return new Fixture(student, first, firstLecture);
    }

    private long statements(UserAccount as, MockHttpServletRequestBuilder request) throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mockMvc.perform(request.with(user(userDetailsService.loadUserByUsername(as.getEmail()))))
                .andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    private void assertConstant(String path, Function<Fixture, MockHttpServletRequestBuilder> request,
                                Fixture small, Fixture large) throws Exception {
        long s = statements(small.student(), request.apply(small));
        long l = statements(large.student(), request.apply(large));
        System.out.printf("H-03 query budget: %s small=%d large=%d%n", path, s, l);
        assertThat(l).as("%s: statements for the large vs small fixture (N+1?)", path).isEqualTo(s);
        assertThat(l).as("%s: statement budget", path).isLessThanOrEqualTo(BUDGET);
    }

    @org.junit.jupiter.api.Test
    @DisplayName("Student hot paths cost a constant, small number of statements")
    void hotPathsHaveConstantStatementCounts() throws Exception {
        Fixture small = fixture(1, 2, 1, 1);
        Fixture large = fixture(4, 8, 4, 4);

        List<String> failures = new ArrayList<>();
        for (var path : List.<Object[]>of(
                new Object[]{"dashboard courses", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/student/courses")},
                new Object[]{"dashboard live", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/student/live-sessions")},
                new Object[]{"resume", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/student/courses/" + f.course().getId() + "/resume")},
                new Object[]{"player lectures", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/courses/" + f.course().getId() + "/lectures")},
                new Object[]{"in-player quiz", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/assessments/lecture/" + f.firstLecture().getId())},
                new Object[]{"media descriptor", (Function<Fixture, MockHttpServletRequestBuilder>) f -> get("/api/contents/"
                        + courseContentRepository.findByLegacyLectureId(f.firstLecture().getId()).orElseThrow().getContentId() + "/playback")})) {
            try {
                @SuppressWarnings("unchecked")
                Function<Fixture, MockHttpServletRequestBuilder> request = (Function<Fixture, MockHttpServletRequestBuilder>) path[1];
                assertConstant((String) path[0], request, small, large);
            } catch (AssertionError e) {
                failures.add(e.getMessage().replace('\n', ' '));
            }
        }
        assertThat(failures).as("hot paths over budget").isEmpty();
    }
}
