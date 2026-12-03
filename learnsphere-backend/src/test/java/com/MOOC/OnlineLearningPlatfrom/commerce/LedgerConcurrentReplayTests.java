package com.MOOC.OnlineLearningPlatfrom.commerce;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.PaymentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.RoyaltyRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * H-05 / M-07 (CLAUDE.md "one ledger row per gateway payment id"; A-21): the payments service may
 * deliver the same captured payment twice at the same moment (webhook + verify, or a retry). The
 * check-then-insert in `/internal/enroll` let both through; the ledger must end with exactly one row,
 * one enrolment and one royalty credit, and both callers must get a success answer.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LedgerConcurrentReplayTests extends PostgresIntegrationTest {

    private static final int ROUNDS = 12;
    private static final int CALLERS = 6;

    @Autowired private TestRestTemplate rest;
    @Autowired private CourseRepository courseRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private RoyaltyRepository royaltyRepository;
    @Autowired private JdbcTemplate jdbc;

    @Value("${internal.api.key}")
    private String internalApiKey;

    @Test
    void concurrentDeliveriesOfOneGatewayPaymentLeaveOneLedgerRow() throws Exception {
        UserAccount teacher = user("teacher.replay@learnsphere.test");
        Course course = new Course();
        course.setTitle("Concurrent replay course");
        course.setStatus(Course.Status.LIVE);
        course.setIsPublished(true);
        course.setPrice(new BigDecimal("1000.00"));
        course.setTeacher(teacher);
        course = courseRepository.save(course);

        ExecutorService pool = Executors.newFixedThreadPool(CALLERS);
        List<Integer> statuses = new ArrayList<>();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                UserAccount student = user("student.replay" + round + "@learnsphere.test");
                String body = "{\"userId\":" + student.getUserId() + ",\"courseId\":" + course.getId()
                        + ",\"orderId\":\"order_replay_" + round + "\",\"paymentId\":\"pay_replay_" + round + "\"}";
                CountDownLatch start = new CountDownLatch(1);
                List<Future<ResponseEntity<Map>>> calls = new ArrayList<>();
                for (int i = 0; i < CALLERS; i++) {
                    calls.add(pool.submit(() -> {
                        start.await();
                        return rest.postForEntity("/internal/enroll", request(body), Map.class);
                    }));
                }
                start.countDown();
                for (Future<ResponseEntity<Map>> call : calls) statuses.add(call.get().getStatusCode().value());

                assertThat(jdbc.queryForObject("select count(*) from payments where gateway_payment_id = ?",
                        Long.class, "pay_replay_" + round)).as("ledger rows, round %d", round).isEqualTo(1L);
                assertThat(enrollmentRepository.findByUserId(student.getUserId())).as("enrolments, round %d", round).hasSize(1);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(statuses).as("every delivery is answered as success").allMatch(s -> s == 200);
        assertThat(jdbc.queryForObject("select count(*) from royalties where course_id = ?", Long.class, course.getId()))
                .as("one royalty credit per captured payment").isEqualTo((long) ROUNDS);
        assertThat(userAccountRepository.findById(teacher.getUserId()).orElseThrow().getRoyaltyBalance())
                .isEqualByComparingTo(new BigDecimal("700.00").multiply(BigDecimal.valueOf(ROUNDS)));
    }

    private HttpEntity<String> request(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Internal-Key", internalApiKey);
        headers.set("X-Service-Id", "payments-service");
        return new HttpEntity<>(body, headers);
    }

    private UserAccount user(String email) {
        UserAccount u = new UserAccount();
        u.setEmail(email);
        u.setFullName(email);
        u.setPassword("hash");
        u.setRoyaltyBalance(BigDecimal.ZERO);
        return userAccountRepository.save(u);
    }
}
