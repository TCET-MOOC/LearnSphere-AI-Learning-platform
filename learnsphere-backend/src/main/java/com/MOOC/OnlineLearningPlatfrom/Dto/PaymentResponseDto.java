package com.MOOC.OnlineLearningPlatfrom.Dto;

import com.MOOC.OnlineLearningPlatfrom.Entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponseDto {
    private Long id;
    private Long courseId;
    private String courseTitle;
    private BigDecimal amount;
    private String currency;
    private String status;
    private String gatewayOrderId;
    private String gatewayPaymentId;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;

    private String department;
    private String thumbnail;

    public static String normalizeStatus(Payment.Status status) {
        if (status == null) {
            return null;
        }
        // H-05 (M-07, V31): the ledger now stores the API vocabulary CREATED/PAID/FAILED itself.
        return status.name();
    }

    public static PaymentResponseDto from(Payment payment) {
        PaymentResponseDto dto = new PaymentResponseDto();
        dto.id = payment.getId();
        if (payment.getCourse() != null) {
            dto.courseId = payment.getCourse().getId();
            dto.courseTitle = payment.getCourse().getTitle();
            dto.department = payment.getCourse().getDepartment() != null
                    ? payment.getCourse().getDepartment().getName()
                    : payment.getCourse().getDepartmentLabel();
            dto.thumbnail = payment.getCourse().getThumbnail();
        }
        dto.amount = payment.getAmount();
        dto.currency = payment.getCurrency();
        dto.status = normalizeStatus(payment.getStatus());
        dto.gatewayOrderId = payment.getGatewayOrderId();
        dto.gatewayPaymentId = payment.getGatewayPaymentId();
        dto.createdAt = payment.getCreatedAt();
        dto.paidAt = payment.getPaidAt();
        return dto;
    }

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public String getCourseTitle() { return courseTitle; }
    public String getDepartment() { return department; }
    public String getThumbnail() { return thumbnail; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getStatus() { return status; }
    public String getGatewayOrderId() { return gatewayOrderId; }
    public String getGatewayPaymentId() { return gatewayPaymentId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getPaidAt() { return paidAt; }
}
