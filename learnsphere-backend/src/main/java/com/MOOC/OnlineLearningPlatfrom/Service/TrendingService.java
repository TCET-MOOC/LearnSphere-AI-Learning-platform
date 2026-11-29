package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Dto.TrendingCourseDto;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.FeedbackRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * W8-06 (spec §4 SCR-11; NFR-03): trending LIVE courses ranked by enrolments in the last 30 days,
 * then lesson completions in the last 30 days, then total enrolments, then newest. Rows carry the
 * real counts and rating; there is no invented score. Four statements per snapshot.
 */
@Service
public class TrendingService {

    public static final int WINDOW_DAYS = 30;
    public static final int MAX_LIMIT = 20;
    public static final int DEFAULT_LIMIT = 10;
    public static final String RANKED_BY = "RECENT_ENROLMENTS_30D";

    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserProgressRepository userProgressRepository;
    private final FeedbackRepository feedbackRepository;

    public TrendingService(CourseRepository courseRepository, EnrollmentRepository enrollmentRepository,
                           UserProgressRepository userProgressRepository, FeedbackRepository feedbackRepository) {
        this.courseRepository = courseRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userProgressRepository = userProgressRepository;
        this.feedbackRepository = feedbackRepository;
    }

    public int validateLimit(Integer limit) {
        int n = limit == null ? DEFAULT_LIMIT : limit;
        if (n < 1 || n > MAX_LIMIT) throw new BadRequestException("limit must be between 1 and " + MAX_LIMIT + ".");
        return n;
    }

    private record Signals(long id, long total, long recent, long completions) {}

    @Transactional(readOnly = true)
    public List<TrendingCourseDto> trending(int limit) {
        LocalDateTime since = LocalDateTime.now().minusDays(WINDOW_DAYS);

        Map<Long, Long> completions = new HashMap<>();
        for (Object[] row : userProgressRepository.completionsSince(since)) {
            completions.put((Long) row[0], (Long) row[1]);
        }
        List<Signals> ranked = new ArrayList<>();
        for (Object[] row : enrollmentRepository.trendingEnrolmentCounts(since)) {
            long id = (Long) row[0];
            ranked.add(new Signals(id, (Long) row[1], row[2] == null ? 0 : ((Number) row[2]).longValue(),
                    completions.getOrDefault(id, 0L)));
        }
        ranked.sort(Comparator.comparingLong(Signals::recent).reversed()
                .thenComparing(Comparator.comparingLong(Signals::completions).reversed())
                .thenComparing(Comparator.comparingLong(Signals::total).reversed())
                .thenComparing(Comparator.comparingLong(Signals::id).reversed()));
        List<Signals> top = ranked.subList(0, Math.min(limit, ranked.size()));
        if (top.isEmpty()) return List.of();

        List<Long> ids = top.stream().map(Signals::id).toList();
        Map<Long, Course> courses = new HashMap<>();
        for (Course c : courseRepository.findByIdIn(ids)) courses.put(c.getId(), c);
        Map<Long, Object[]> ratings = new HashMap<>();
        for (Object[] row : feedbackRepository.ratingStats(ids)) ratings.put((Long) row[0], row);

        List<TrendingCourseDto> out = new ArrayList<>();
        int rank = 1;
        for (Signals s : top) {
            Course c = courses.get(s.id());
            if (c == null) continue;
            Object[] rating = ratings.get(s.id());
            Double average = rating == null || rating[1] == null ? null
                    : Math.round(((Number) rating[1]).doubleValue() * 10) / 10.0;
            long ratingCount = rating == null ? 0 : ((Number) rating[2]).longValue();
            out.add(new TrendingCourseDto(c.getId(), c.getTitle(), c.getThumbnail(),
                    c.getTeacher() == null ? null : c.getTeacher().getFullName(),
                    c.getTeacher() == null ? null : c.getTeacher().getUserId(),
                    c.getDepartment() != null ? c.getDepartment().getName() : c.getDepartmentLabel(),
                    s.total(), s.recent(), s.completions(), average, ratingCount, rank++, RANKED_BY, WINDOW_DAYS));
        }
        return out;
    }
}
