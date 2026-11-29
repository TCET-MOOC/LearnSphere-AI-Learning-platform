package com.MOOC.OnlineLearningPlatfrom.commerce;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.Payment;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserProgress;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.PaymentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserProgressRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-07 (spec §4 SCR-53/54): admin reports come from the payment ledger and canonical progress —
 * monthly revenue (SUCCESS only, by paid date), course performance (enrolments, completion as
 * every content item complete, revenue), and at-risk learners (enrolled ≥ 14 days, under 40 % of
 * lessons complete, not finished). CSV exports are server-generated, formula-safe, admin-only and
 * {@code private, no-store}; the summary is also available as a PDF.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminReportsAndExportsTests extends PostgresIntegrationTest {

    private static final String TITLE = "=HYPERLINK(\"http://evil\") zqrep";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private UserProgressRepository userProgressRepository;
    @Autowired private PaymentRepository paymentRepository;

    private Course course;
    private UserAccount finisher;
    private UserAccount stalled;
    private UserAccount newcomer;

    private RequestPostProcessor admin() {
        return user(userDetailsService.loadUserByUsername("admin@learnsphere.com"));
    }

    @BeforeEach
    void setUp() {
        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        finisher = userAccountRepository.findByEmail("student@learnsphere.com");
        stalled = userAccountRepository.findByEmail("external@learnsphere.com");
        newcomer = userAccountRepository.findByEmail("pending@learnsphere.com");

        course = new Course();
        course.setTitle(TITLE);
        course.setTeacher(teacher);
        course.setStatus(Course.Status.LIVE);
        course.setPrice(new BigDecimal("500.00"));
        course = courseRepository.save(course);
        Module m = new Module();
        m.setCourse(course);
        m.setTitle("M");
        m.setPosition(1);
        m = moduleRepository.save(m);
        CourseContent c1 = content(m, 1);
        CourseContent c2 = content(m, 2);

        enrol(finisher, 30);
        enrol(stalled, 30);
        enrol(newcomer, 2);
        complete(finisher, c1);
        complete(finisher, c2);
    }

    private CourseContent content(Module m, int pos) {
        CourseContent c = new CourseContent();
        c.setModule(m);
        c.setTitle("L" + pos);
        c.setContentType("VIDEO");
        c.setPosition(pos);
        return courseContentRepository.save(c);
    }

    private void enrol(UserAccount u, int daysAgo) {
        Enrollment e = new Enrollment();
        e.setUserId(u.getUserId());
        e.setCourse(course);
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now().minusDays(daysAgo));
        enrollmentRepository.save(e);
    }

    private void complete(UserAccount u, CourseContent c) {
        UserProgress p = new UserProgress();
        p.setUserId(u.getUserId());
        p.setContent(c);
        p.setProgressPercent(new BigDecimal("100.00"));
        p.setCompletedAt(LocalDateTime.now().minusDays(1));
        userProgressRepository.save(p);
    }

    private void pay(UserAccount u, String amount, Payment.Status status, LocalDateTime paidAt, String id) {
        Payment p = new Payment();
        p.setUser(u);
        p.setCourse(course);
        p.setAmount(new BigDecimal(amount));
        p.setStatus(status);
        p.setGatewayOrderId("order_" + id);
        p.setGatewayPaymentId("pay_" + id);
        p.setPaidAt(paidAt);
        paymentRepository.save(p);
    }

    private JsonNode summary() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/reports/summary").with(admin())).andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString());
    }

    private static BigDecimal monthAmount(JsonNode summary, YearMonth month) {
        for (JsonNode m : summary.get("monthlyRevenue")) {
            if (m.get("month").asText().equals(month.toString())) return new BigDecimal(m.get("amount").asText());
        }
        return BigDecimal.ZERO;
    }

    private String csv(String report) throws Exception {
        return mockMvc.perform(get("/api/admin/reports/export/" + report + ".csv").with(admin()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void reportsAreAdminOnly() throws Exception {
        mockMvc.perform(get("/api/admin/reports/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/reports/export/courses.csv")
                        .with(user(userDetailsService.loadUserByUsername("student@learnsphere.com"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/reports/export/nonsense.csv").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void monthlyRevenueComesFromSuccessfulPaymentsByPaidDate() throws Exception {
        YearMonth thisMonth = YearMonth.now();
        YearMonth lastMonth = thisMonth.minusMonths(1);
        JsonNode before = summary();
        assertThat(before.get("monthlyRevenue")).hasSize(12);

        pay(finisher, "500.00", Payment.Status.SUCCESS, LocalDateTime.now(), "w807a");
        pay(stalled, "300.00", Payment.Status.SUCCESS, lastMonth.atDay(10).atTime(9, 0), "w807b");
        pay(newcomer, "999.00", Payment.Status.FAILED, LocalDateTime.now(), "w807c");

        JsonNode after = summary();
        assertThat(monthAmount(after, thisMonth).subtract(monthAmount(before, thisMonth))).isEqualByComparingTo("500.00");
        assertThat(monthAmount(after, lastMonth).subtract(monthAmount(before, lastMonth))).isEqualByComparingTo("300.00");

        String revenue = csv("revenue");
        assertThat(revenue.lines().findFirst().orElse("")).isEqualTo("month,amount_inr,payments");
        assertThat(revenue).contains(thisMonth + ",");
    }

    @Test
    void coursePerformanceUsesCanonicalCompletionAndTheLedger() throws Exception {
        pay(finisher, "500.00", Payment.Status.SUCCESS, LocalDateTime.now(), "w807d");
        JsonNode summary = summary();

        JsonNode row = null;
        for (JsonNode r : summary.get("coursePerformance")) {
            if (r.get("courseId").asLong() == course.getId()) row = r;
        }
        assertThat(row).as("course performance row").isNotNull();
        assertThat(row.get("enrolments").asLong()).isEqualTo(3);
        assertThat(row.get("completed").asLong()).isEqualTo(1);
        assertThat(row.get("completionRate").asDouble()).isEqualTo(33.3);
        assertThat(new BigDecimal(row.get("revenue").asText())).isEqualByComparingTo("500.00");
        assertThat(summary.get("completionRate").isNumber()).isTrue();
        assertThat(summary.get("atRiskLearners").asLong()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void atRiskExportListsStalledLearnersOnlyAndIsFormulaSafe() throws Exception {
        String atRisk = csv("at-risk");
        List<String> ours = atRisk.lines().filter(l -> l.contains("zqrep")).toList();

        assertThat(atRisk.lines().findFirst().orElse("")).isEqualTo("learner,course,completed_items,total_items,enrolled_on");
        assertThat(ours).hasSize(1);
        assertThat(ours.get(0)).contains(stalled.getFullName()).contains(",0,2,");
        assertThat(atRisk).doesNotContain(newcomer.getEmail()).doesNotContain(finisher.getEmail());
        // The title starts with "=", so the cell is prefixed with ' and quoted (no formula in a spreadsheet).
        assertThat(ours.get(0)).contains("\"'=HYPERLINK(\"\"http://evil\"\") zqrep\"");

        String courses = csv("courses");
        assertThat(courses.lines().findFirst().orElse("")).isEqualTo("course,status,enrolments,completed,completion_rate_pct,revenue_inr");
        assertThat(courses).contains("\"'=HYPERLINK(");
    }

    @Test
    void summaryIsAlsoAPdf() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/admin/reports/export/summary.pdf").with(admin()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andReturn();
        byte[] pdf = r.getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
