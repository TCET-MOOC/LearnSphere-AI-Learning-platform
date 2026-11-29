package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.UserProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserProgressRepository extends JpaRepository<UserProgress, Long> {

    /** W8-07: completed canonical content items per learner and course: {userId, courseId, count}. */
    @Query("select p.userId, m.course.id, count(p) from UserProgress p join p.content c join c.module m "
            + "where p.completedAt is not null group by p.userId, m.course.id")
    List<Object[]> completedItemsByLearnerAndCourse();

    /** W8-06: lesson completions per course since a time: {courseId, count}. One statement. */
    @Query("select m.course.id, count(p) from UserProgress p join p.content c join c.module m "
            + "where p.completedAt >= :since group by m.course.id")
    List<Object[]> completionsSince(@Param("since") java.time.LocalDateTime since);
    Optional<UserProgress> findByUserIdAndLecture_Id(Long userId, Long lectureId);
    Optional<UserProgress> findByUserIdAndContent_ContentId(Long userId, Long contentId);
    List<UserProgress> findByUserId(Long userId);
    List<UserProgress> findByUserIdAndLecture_Course_Id(Long userId, Long courseId);

    @Query("SELECT up FROM UserProgress up " +
           "LEFT JOIN up.content c " +
           "LEFT JOIN c.module m " +
           "LEFT JOIN m.course mc " +
           "LEFT JOIN up.lecture l " +
           "LEFT JOIN l.course lc " +
           "WHERE up.userId = :userId AND (mc.id = :courseId OR lc.id = :courseId)")
    List<UserProgress> findByUserIdAndCourseId(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Query("SELECT up FROM UserProgress up " +
           "LEFT JOIN up.content c " +
           "LEFT JOIN c.module m " +
           "LEFT JOIN m.course mc " +
           "LEFT JOIN up.lecture l " +
           "LEFT JOIN l.course lc " +
           "WHERE (mc.id = :courseId OR lc.id = :courseId)")
    List<UserProgress> findByCourseId(@Param("courseId") Long courseId);
}
