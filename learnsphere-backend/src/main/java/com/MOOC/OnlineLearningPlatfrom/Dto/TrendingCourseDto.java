package com.MOOC.OnlineLearningPlatfrom.Dto;

/**
 * W8-06: one trending row. Every number is a real count; {@code averageRating} is null when the
 * course has no ratings; {@code rankedBy} names the primary signal (no composite score).
 */
public record TrendingCourseDto(
        Long id,
        String title,
        String thumbnail,
        String teacherName,
        Long teacherId,
        String department,
        long enrolledCount,
        long recentEnrolments,
        long recentCompletions,
        Double averageRating,
        long ratingCount,
        int rank,
        String rankedBy,
        int windowDays) {
}
