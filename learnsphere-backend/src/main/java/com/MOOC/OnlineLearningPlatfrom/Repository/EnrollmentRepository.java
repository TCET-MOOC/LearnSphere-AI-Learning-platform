package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    /** W8-07: student enrolments in LIVE courses: {userId, courseId, enrolledAt}. One statement. */
    @Query("select e.userId, e.course.id, e.enrolledAt from Enrollment e "
            + "where e.role = 'STUDENT' and e.course.status = com.MOOC.OnlineLearningPlatfrom.Entity.Course.Status.LIVE")
    List<Object[]> liveStudentEnrolments();

    /** W8-06: student enrolments per LIVE course: {courseId, total, since}. One statement. */
    @Query("select e.course.id, count(e), sum(case when e.enrolledAt >= :since then 1 else 0 end) "
            + "from Enrollment e where e.course.status = com.MOOC.OnlineLearningPlatfrom.Entity.Course.Status.LIVE "
            + "and e.role = 'STUDENT' group by e.course.id")
    List<Object[]> trendingEnrolmentCounts(@org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);
    List<Enrollment> findByUserId(Long userId);
    Optional<Enrollment> findByUserIdAndCourse_Id(Long userId, Long courseId);
    boolean existsByUserIdAndCourse_Id(Long userId, Long courseId);
    Optional<Enrollment> findByUserIdAndCourse_IdAndRole(Long userId, Long courseId, String role);
    boolean existsByUserIdAndCourse_IdAndRole(Long userId, Long courseId, String role);
    List<Enrollment> findByCourse_Id(Long courseId);
    long countByCourse_Id(Long courseId);

    @Query("SELECT COUNT(e) FROM Enrollment e WHERE e.course.price IS NOT NULL AND e.course.price > 0")
    long countPaidEnrollments();
}
