package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.PaymentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * W8-07 (spec §4 SCR-53/54): admin analytics from the payment ledger and canonical progress, in
 * grouped statements.
 * <ul>
 *   <li>Revenue: SUCCESS payments only, by paid month.</li>
 *   <li>Completion: an enrolment is complete when every content item of the course is complete
 *       (same rule as {@code EnrollmentServiceImpl}, W3-05).</li>
 *   <li>At risk: enrolled at least {@link #AT_RISK_GRACE_DAYS} days, not complete, and under
 *       {@link #AT_RISK_COMPLETION_THRESHOLD} of items complete (the 40 % lesson threshold of the
 *       teacher standings, with a grace period so new learners are not flagged).</li>
 * </ul>
 */
@Service
public class LearningAnalyticsService {

    public static final double AT_RISK_COMPLETION_THRESHOLD = 0.40;
    public static final int AT_RISK_GRACE_DAYS = 14;
    public static final int REVENUE_MONTHS = 12;

    public record MonthRevenue(String month, BigDecimal amount, long payments) {}

    public record CoursePerformance(Long courseId, String title, String status, long enrolments, long completed,
                                    double completionRate, BigDecimal revenue) {}

    public record AtRiskLearner(String learner, String course, long completedItems, long totalItems, LocalDate enrolledOn) {}

    public record Analytics(List<MonthRevenue> monthlyRevenue, List<CoursePerformance> courses,
                            long enrolments, long completedEnrolments, double completionRate,
                            List<AtRiskLearner> atRisk) {}

    private final CourseRepository courseRepository;
    private final CourseContentRepository courseContentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserProgressRepository userProgressRepository;
    private final PaymentRepository paymentRepository;
    private final UserAccountRepository userAccountRepository;

    public LearningAnalyticsService(CourseRepository courseRepository, CourseContentRepository courseContentRepository,
                                    EnrollmentRepository enrollmentRepository, UserProgressRepository userProgressRepository,
                                    PaymentRepository paymentRepository, UserAccountRepository userAccountRepository) {
        this.courseRepository = courseRepository;
        this.courseContentRepository = courseContentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userProgressRepository = userProgressRepository;
        this.paymentRepository = paymentRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(readOnly = true)
    public Analytics analytics() {
        LocalDateTime now = LocalDateTime.now();

        // Revenue by month (zero-filled, oldest first).
        YearMonth first = YearMonth.from(now).minusMonths(REVENUE_MONTHS - 1L);
        Map<YearMonth, MonthRevenue> months = new LinkedHashMap<>();
        for (int i = 0; i < REVENUE_MONTHS; i++) {
            YearMonth m = first.plusMonths(i);
            months.put(m, new MonthRevenue(m.toString(), BigDecimal.ZERO, 0));
        }
        for (Object[] row : paymentRepository.successfulRevenueByMonth(first.atDay(1).atStartOfDay())) {
            YearMonth m = YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue());
            if (months.containsKey(m)) {
                months.put(m, new MonthRevenue(m.toString(), (BigDecimal) row[2], ((Number) row[3]).longValue()));
            }
        }

        // Canonical progress per course.
        List<Course> live = courseRepository.findByStatus(Course.Status.LIVE);
        Map<Long, Course> courses = new HashMap<>();
        live.forEach(c -> courses.put(c.getId(), c));
        Map<Long, Long> totals = new HashMap<>();
        if (!courses.isEmpty()) {
            for (Object[] row : courseContentRepository.countByCourseIds(courses.keySet())) {
                totals.put((Long) row[0], (Long) row[1]);
            }
        }
        Map<String, Long> completedItems = new HashMap<>();
        for (Object[] row : userProgressRepository.completedItemsByLearnerAndCourse()) {
            completedItems.put(row[0] + ":" + row[1], (Long) row[2]);
        }
        Map<Long, BigDecimal> revenueByCourse = new HashMap<>();
        for (Object[] row : paymentRepository.successfulRevenueByCourse()) {
            revenueByCourse.put((Long) row[0], (BigDecimal) row[1]);
        }

        Map<Long, long[]> perCourse = new HashMap<>();   // {enrolments, completed}
        List<Object[]> riskRows = new ArrayList<>();      // {userId, courseId, done, total, enrolledAt}
        long enrolments = 0;
        long completed = 0;
        for (Object[] row : enrollmentRepository.liveStudentEnrolments()) {
            Long userId = (Long) row[0];
            Long courseId = (Long) row[1];
            LocalDateTime enrolledAt = (LocalDateTime) row[2];
            long total = totals.getOrDefault(courseId, 0L);
            long done = completedItems.getOrDefault(userId + ":" + courseId, 0L);
            boolean complete = total > 0 && done >= total;

            long[] stats = perCourse.computeIfAbsent(courseId, k -> new long[2]);
            stats[0]++;
            enrolments++;
            if (complete) {
                stats[1]++;
                completed++;
            }
            boolean pastGrace = enrolledAt != null && !enrolledAt.isAfter(now.minusDays(AT_RISK_GRACE_DAYS));
            if (!complete && pastGrace && total > 0 && (double) done / total < AT_RISK_COMPLETION_THRESHOLD) {
                riskRows.add(new Object[]{userId, courseId, done, total, enrolledAt});
            }
        }

        List<CoursePerformance> performance = new ArrayList<>();
        for (Course c : live) {
            long[] stats = perCourse.getOrDefault(c.getId(), new long[2]);
            performance.add(new CoursePerformance(c.getId(), c.getTitle(), c.getStatus().name(), stats[0], stats[1],
                    rate(stats[1], stats[0]), revenueByCourse.getOrDefault(c.getId(), BigDecimal.ZERO)));
        }
        performance.sort(Comparator.comparingLong(CoursePerformance::enrolments).reversed()
                .thenComparing(CoursePerformance::courseId));

        Set<Long> learnerIds = new HashSet<>();
        riskRows.forEach(r -> learnerIds.add((Long) r[0]));
        Map<Long, String> names = new HashMap<>();
        for (UserAccount u : userAccountRepository.findAllById(learnerIds)) names.put(u.getUserId(), u.getFullName());
        List<AtRiskLearner> atRisk = new ArrayList<>();
        for (Object[] r : riskRows) {
            atRisk.add(new AtRiskLearner(names.getOrDefault((Long) r[0], ""), courses.get((Long) r[1]).getTitle(),
                    (Long) r[2], (Long) r[3], ((LocalDateTime) r[4]).toLocalDate()));
        }
        atRisk.sort(Comparator.comparing(AtRiskLearner::course).thenComparing(AtRiskLearner::learner));

        return new Analytics(new ArrayList<>(months.values()), performance, enrolments, completed,
                rate(completed, enrolments), atRisk);
    }

    private static double rate(long part, long whole) {
        return whole == 0 ? 0.0 : Math.round(part * 1000.0 / whole) / 10.0;
    }
}
