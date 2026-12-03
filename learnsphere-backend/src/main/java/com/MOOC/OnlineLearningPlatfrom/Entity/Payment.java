package com.MOOC.OnlineLearningPlatfrom.Entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One row of the single money ledger (CLAUDE.md "one model per domain"). Rows are written by
 * `POST /internal/enroll` when the Razorpay microservice reports a captured payment.
 * H-05 / M-07 (V31): one row per gateway payment id (UNIQUE), user/course/amount required,
 * amount > 0, status CREATED/PAID/FAILED.
 */
@Entity
@Table(name = "payments")
@Data
@NoArgsConstructor
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @ManyToOne
    @JoinColumn(name = "course_id")
    private Course course;

    private BigDecimal amount;

    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    private Status status = Status.CREATED;

    private String gatewayOrderId;

    private String gatewayPaymentId;

    private LocalDateTime createdAt;

    private LocalDateTime paidAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public enum Status {
        /** Order created, not paid (the retired simulated checkout wrote these). */
        CREATED,
        /** Captured by the gateway; counts as revenue. */
        PAID,
        FAILED
    }
}
