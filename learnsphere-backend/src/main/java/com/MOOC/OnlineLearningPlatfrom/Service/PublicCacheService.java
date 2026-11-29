package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Dto.CourseResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Entity.Department;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * W2-11 / W5-09: Public read cache service managing Caffeine DTO caches and per-key generation tracking for ETags.
 * Rules: NFR-02, NFR-03, A-04, W2-02, W2-03, W5-09.
 */
public interface PublicCacheService {

    record CacheResult<T>(T data, String etag) {}

    /** W8-05: one public catalogue page; {@code key} covers every parameter that changes the page. */
    CacheResult<com.MOOC.OnlineLearningPlatfrom.Dto.PageResponse<CourseResponseDto>> getCoursesCatalogue(
            String key,
            Supplier<com.MOOC.OnlineLearningPlatfrom.Dto.PageResponse<CourseResponseDto>> loader);

    CacheResult<CourseResponseDto> getCourseDetail(
            Long courseId,
            Supplier<CourseResponseDto> loader);

    CacheResult<List<Department>> getDepartments(
            Supplier<List<Department>> loader);

    CacheResult<Department> getDepartmentDetail(
            Long departmentId,
            Supplier<Department> loader);

    CacheResult<List<CourseResponseDto>> getDepartmentCourses(
            Long departmentId,
            Supplier<List<CourseResponseDto>> loader);

    CacheResult<Map<String, Object>> getCourseFeedbackAvg(
            Long courseId,
            Supplier<Map<String, Object>> loader);

    void invalidateCourse(Long courseId);

    void invalidateAllCourses();

    void invalidateDepartments();

    void invalidateDepartment(Long departmentId);

    void invalidateCourseFeedbackAvg(Long courseId);

    /** W8-11: public outline of a LIVE course (≤ 60 s); cleared by invalidateCourse. */
    CacheResult<CourseOutlineService.Outline> getCourseOutline(Long courseId, Supplier<CourseOutlineService.Outline> loader);

    /** W8-12: public instructor profile (≤ 60 s). */
    CacheResult<InstructorProfileService.Profile> getInstructorProfile(Long teacherId, Supplier<InstructorProfileService.Profile> loader);

    void invalidateInstructor(Long teacherId);

    /** W8-06: trending snapshot (≤ 60 s) for one limit. */
    CacheResult<List<com.MOOC.OnlineLearningPlatfrom.Dto.TrendingCourseDto>> getTrending(
            int limit, Supplier<List<com.MOOC.OnlineLearningPlatfrom.Dto.TrendingCourseDto>> loader);

    /** W8-06: drop every trending snapshot (called after commit of enrolment/rating writes). */
    void invalidateTrending();

    long getHitCount();

    long getMissCount();
}
