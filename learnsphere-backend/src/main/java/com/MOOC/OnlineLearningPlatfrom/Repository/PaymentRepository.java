package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** W8-07: SUCCESS ledger by month since a date: {year, month, sum, count}. */
    @org.springframework.data.jpa.repository.Query("select extract(year from p.paidAt), extract(month from p.paidAt), sum(p.amount), count(p) "
            + "from Payment p where p.status = com.MOOC.OnlineLearningPlatfrom.Entity.Payment.Status.PAID and p.paidAt >= :since "
            + "group by extract(year from p.paidAt), extract(month from p.paidAt)")
    java.util.List<Object[]> successfulRevenueByMonth(@org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);

    /** W8-07: SUCCESS ledger per course: {courseId, sum}. */
    @org.springframework.data.jpa.repository.Query("select p.course.id, sum(p.amount) from Payment p "
            + "where p.status = com.MOOC.OnlineLearningPlatfrom.Entity.Payment.Status.PAID and p.course is not null group by p.course.id")
    java.util.List<Object[]> successfulRevenueByCourse();
    List<Payment> findByUser_UserIdOrderByCreatedAtDesc(Long userId);
    /** Latest ledger rows for one account, newest first (admin Inspect, W7-12). */
    List<Payment> findTop10ByUser_UserIdOrderByCreatedAtDescIdDesc(Long userId);
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);
    Optional<Payment> findByGatewayPaymentId(String gatewayPaymentId);
    boolean existsByGatewayPaymentId(String gatewayPaymentId);
    Optional<Payment> findByUser_UserIdAndCourse_IdAndStatus(Long userId, Long courseId, Payment.Status status);
    boolean existsByUser_UserIdAndCourse_Id(Long userId, Long courseId);
    boolean existsByUser_UserIdAndCourse_IdAndStatus(Long userId, Long courseId, Payment.Status status);
    long countByCourse_IdAndStatus(Long courseId, Payment.Status status);
    List<Payment> findByCourse_IdAndStatus(Long courseId, Payment.Status status);

    /** Targeted query: fetch only SUCCESS payments with their course/user eagerly, avoiding full table scan. */
    @Query("SELECT p FROM Payment p LEFT JOIN FETCH p.course c LEFT JOIN FETCH c.teacher WHERE p.status = :status AND p.amount IS NOT NULL")
    List<Payment> findByStatusWithRelations(Payment.Status status);

    /** Count-only query for total revenue calculation — no data transfer, minimal lock time. */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = :status AND p.amount IS NOT NULL")
    java.math.BigDecimal sumAmountByStatus(Payment.Status status);

    long countByStatus(Payment.Status status);

    /**
     * H-05 / M-07: records a captured payment once. Two deliveries of one gateway payment id at the
     * same moment both pass a "does it exist?" check; on the UNIQUE constraint the second insert waits
     * for the first transaction and then inserts nothing. Returns 1 when this call wrote the row.
     */
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at, paid_at) "
            + "VALUES (:userId, :courseId, :amount, 'INR', 'PAID', :orderId, :paymentId, now(), now()) "
            + "ON CONFLICT (gateway_payment_id) DO NOTHING", nativeQuery = true)
    int insertPaidOnce(@org.springframework.data.repository.query.Param("userId") Long userId,
                       @org.springframework.data.repository.query.Param("courseId") Long courseId,
                       @org.springframework.data.repository.query.Param("amount") java.math.BigDecimal amount,
                       @org.springframework.data.repository.query.Param("orderId") String orderId,
                       @org.springframework.data.repository.query.Param("paymentId") String paymentId);
}

