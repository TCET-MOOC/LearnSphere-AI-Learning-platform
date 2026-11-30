package com.learnsphere.payments;

import com.learnsphere.payments.entity.Order;
import com.learnsphere.payments.repository.OrderRepository;
import com.learnsphere.payments.repository.PaymentRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-08 (spec §7; G-F14): an operator can diagnose a failed payment. Every failure stage increments
 * {@code learnsphere_payment_failures_total{stage}} and writes one {@code payment_failure} log line
 * with the stage, order id, payment id and reason (the trace id comes from the MDC). Prometheus
 * metrics are served only with the configured scrape token.
 */
@SpringBootTest(properties = {
        "main.backend.url=http://127.0.0.1:9",
        "app.metrics.token=test-metrics-token"
})
@AutoConfigureMockMvc
@org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
@ActiveProfiles("test")
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class PaymentFailureObservabilityTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("learnsphere_payments").withUsername("test").withPassword("test");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private MeterRegistry meterRegistry;
    @Value("${app.jwt.secret}") private String jwtSecret;
    @Value("${razorpay.key.secret}") private String razorpaySecret;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        orderRepository.deleteAll();
    }

    private String token(Long userId) {
        var key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().subject("user" + userId + "@learnsphere.test").issuer("learnsphere")
                .audience().add("learnsphere-web").and().claim("userId", userId).claim("roles", List.of("STUDENT"))
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 900_000)).signWith(key).compact();
    }

    private void order(String id, long userId) {
        Order o = new Order();
        o.setRazorpayOrderId(id);
        o.setUserId(userId);
        o.setCourseId(101L);
        o.setAmount(49900);
        o.setCurrency("INR");
        o.setStatus(Order.OrderStatus.CREATED);
        orderRepository.save(o);
    }

    private String signature(String orderId, String paymentId) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(razorpaySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
    }

    private org.springframework.test.web.servlet.ResultActions verify(String orderId, String paymentId, String sig, long userId) throws Exception {
        return mockMvc.perform(post("/api/payments/orders/verify")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(userId))
                .header("X-Request-Id", "trace-" + paymentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"razorpay_order_id\":\"" + orderId + "\",\"razorpay_payment_id\":\"" + paymentId
                        + "\",\"razorpay_signature\":\"" + sig + "\"}"));
    }

    private double failures(String stage) {
        var counter = meterRegistry.find("learnsphere.payment.failures").tag("stage", stage).counter();
        return counter == null ? 0 : counter.count();
    }

    @Test
    void forgedSignatureIsCountedAndLoggedWithIds(CapturedOutput output) throws Exception {
        order("order_obs_sig", 61L);
        double before = failures("verify_signature");

        verify("order_obs_sig", "pay_obs_sig", "forged", 61L);

        assertThat(failures("verify_signature")).isEqualTo(before + 1);
        assertThat(output.getOut()).contains("payment_failure stage=verify_signature order_id=order_obs_sig payment_id=pay_obs_sig")
                .contains("trace-pay_obs_sig");
    }

    @Test
    void enrolmentFailureAfterAVerifiedPaymentIsCountedAndLogged(CapturedOutput output) throws Exception {
        order("order_obs_enrol", 62L);
        double before = failures("enroll");

        verify("order_obs_enrol", "pay_obs_enrol", signature("order_obs_enrol", "pay_obs_enrol"), 62L);

        assertThat(failures("enroll")).isEqualTo(before + 1);
        assertThat(output.getOut()).contains("payment_failure stage=enroll order_id=order_obs_enrol payment_id=pay_obs_enrol");
    }

    /** H-02 (from W8-08): the response must not claim an enrolment that did not happen. */
    @Test
    void enrolmentFailureIsReportedAsPendingNotConfirmed() throws Exception {
        order("order_obs_pending", 63L);

        verify("order_obs_pending", "pay_obs_pending", signature("order_obs_pending", "pay_obs_pending"), 63L)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ENROLLMENT_PENDING"))
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.not(containsString("enrollment confirmed"))))
                .andExpect(jsonPath("$.payment_id").value("pay_obs_pending"));
    }

    @Test
    void prometheusNeedsTheScrapeToken() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer wrong")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer test-metrics-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("learnsphere_payment_failures_total")))
                .andExpect(content().string(containsString("http_server_requests_seconds")));
    }
}
