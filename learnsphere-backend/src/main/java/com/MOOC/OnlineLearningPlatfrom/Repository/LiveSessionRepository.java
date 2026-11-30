package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.LiveSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LiveSessionRepository extends JpaRepository<LiveSession, Long> {
    List<LiveSession> findByTeacher_UserIdOrderByScheduledAtDesc(Long teacherId);

    /** H-03: only the sessions of the given courses, course fetched (was findAll() + filter + one course load per session). */
    @org.springframework.data.jpa.repository.Query("select s from LiveSession s join fetch s.course c where c.id in :courseIds")
    List<LiveSession> findWithCourseByCourseIdIn(@org.springframework.data.repository.query.Param("courseIds") java.util.Collection<Long> courseIds);

    @org.springframework.data.jpa.repository.Query("select s from LiveSession s left join fetch s.course")
    List<LiveSession> findAllWithCourse();
}
