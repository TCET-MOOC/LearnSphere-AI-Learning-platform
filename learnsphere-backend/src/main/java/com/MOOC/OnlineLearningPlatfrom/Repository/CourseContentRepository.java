package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseContentRepository extends JpaRepository<CourseContent, Long> {
    List<CourseContent> findByModule_ModuleIdOrderByPositionAsc(Long moduleId);
    List<CourseContent> findByModule_Course_IdOrderByModule_PositionAscPositionAsc(Long courseId);
    /** H-03: the module comes in the same statement (grouping by course no longer loads each module). */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"module"})
    List<CourseContent> findByModule_Course_IdInOrderByModule_PositionAscPositionAsc(java.util.Collection<Long> courseIds);
    java.util.Optional<CourseContent> findByLegacyLectureId(Long legacyLectureId);

    /** H-03: content for a whole lecture list in one statement. */
    List<CourseContent> findByLegacyLectureIdIn(java.util.Collection<Long> legacyLectureIds);

    /** W8-05: canonical content items per course, one statement for a whole catalogue page. Rows are {courseId, count}. */
    @org.springframework.data.jpa.repository.Query("select m.course.id, count(c) from CourseContent c join c.module m where m.course.id in :courseIds group by m.course.id")
    List<Object[]> countByCourseIds(@org.springframework.data.repository.query.Param("courseIds") java.util.Collection<Long> courseIds);
}
