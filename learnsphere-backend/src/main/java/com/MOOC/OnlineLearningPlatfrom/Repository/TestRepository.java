package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TestRepository extends JpaRepository<Test, Long> {
    List<Test> findByCourse_Id(Long courseId);
    /** Tests on the courses one teacher owns (W7-16 teacher assessments screen). */
    List<Test> findByCourse_Teacher_UserIdOrderByTestIdAsc(Long teacherId);
    List<Test> findByLecture_Id(Long lectureId);

    /** H-03: the in-player quiz list with its course in one statement. */
    @org.springframework.data.jpa.repository.Query("select t from Test t left join fetch t.course where t.lecture.id = :lectureId")
    List<Test> findWithCourseByLectureId(@org.springframework.data.repository.query.Param("lectureId") Long lectureId);
    List<Test> findByCourse_IdAndIsRemedial(Long courseId, Boolean isRemedial);

    List<Test> findByContent_ContentId(Long contentId);
    Optional<Test> findFirstByContent_ContentId(Long contentId);
    Optional<Test> findFirstByLecture_Id(Long lectureId);
}
