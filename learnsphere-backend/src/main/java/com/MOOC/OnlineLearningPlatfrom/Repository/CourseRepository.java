package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

    /** W8-05: catalogue pages fetch teacher and department in the same statement (no N+1). */
    @Override
    @EntityGraph(attributePaths = {"teacher", "department"})
    Page<Course> findAll(Specification<Course> spec, Pageable pageable);

    /** W8-06: courses with teacher and department in one statement. */
    @EntityGraph(attributePaths = {"teacher", "department"})
    List<Course> findByIdIn(java.util.Collection<Long> ids);

    Optional<Course> findFirstByTitle(String title);
    List<Course> findByTeacher_UserId(Long teacherId);
    List<Course> findByStatus(Course.Status status);
    List<Course> findByDepartment(Department department);
    List<Course> findByDepartment_DepartmentId(Long departmentId);
    List<Course> findByStatusAndDepartment_DepartmentId(Course.Status status, Long departmentId);
    List<Course> findByDepartmentLabel(String departmentLabel);
    List<Course> findByStatusAndDepartmentLabel(Course.Status status, String departmentLabel);
    long countByTeacher_College_Id(Long collegeId);
    long countByTeacher_UserId(Long teacherId);
}
