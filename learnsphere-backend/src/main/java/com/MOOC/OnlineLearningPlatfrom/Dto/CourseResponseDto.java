package com.MOOC.OnlineLearningPlatfrom.Dto;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CourseResponseDto {
    private Long id;
    private String title;
    private String description;
    private Long teacherId;
    private String teacherName;
    private Long departmentId;
    private String department;
    private String thumbnail;
    private String status;
    private Boolean isPublished;
    private BigDecimal price;
    private LocalDateTime createdAt;
    private long lectureCount;
    private long completedLecturesCount;
    private double progressPercent;
    private boolean completed;
    // W8-10 (A-29; spec §11): overview, server-computed stats and instructor summary (no e-mail).
    private String subtitle;
    private String level;
    private String language;
    private java.util.List<String> learningOutcomes = java.util.List.of();
    private java.util.List<String> requirements = java.util.List.of();
    private java.util.List<String> targetAudience = java.util.List.of();
    private Long previewContentId;
    private LocalDateTime updatedAt;
    private Stats stats;
    private Instructor instructor;

    /** Derived on the server from enrollments, feedback and course_content (AC-27). */
    public record Stats(long enrolledCount, long totalVideoSeconds, long itemCount, Double ratingAverage, long ratingCount) {}

    /** Public instructor fields only (A-29): never e-mail or status. */
    public record Instructor(Long id, String name, String avatarUrl, String headline) {}

    public static CourseResponseDto from(Course course, long lectureCount) {
        CourseResponseDto dto = new CourseResponseDto();
        dto.id = course.getId();
        dto.title = course.getTitle();
        dto.description = course.getDescription();
        if (course.getTeacher() != null) {
            dto.teacherId = course.getTeacher().getUserId();
            dto.teacherName = course.getTeacher().getFullName();
        }
        if (course.getDepartment() != null) {
            dto.departmentId = course.getDepartment().getDepartmentId();
            dto.department = course.getDepartment().getName();
        } else {
            dto.department = course.getDepartmentLabel();
        }
        dto.thumbnail = course.getThumbnail();
        dto.status = course.getStatus() != null ? course.getStatus().name() : null;
        dto.isPublished = course.getStatus() == Course.Status.LIVE;
        dto.price = course.getPrice();
        dto.createdAt = course.getCreatedAt();
        dto.lectureCount = lectureCount;
        dto.subtitle = course.getSubtitle();
        dto.level = course.getLevel() != null ? course.getLevel().name() : null;
        dto.language = course.getLanguage();
        dto.learningOutcomes = course.getLearningOutcomes() != null ? course.getLearningOutcomes() : java.util.List.of();
        dto.requirements = course.getRequirements() != null ? course.getRequirements() : java.util.List.of();
        dto.targetAudience = course.getTargetAudience() != null ? course.getTargetAudience() : java.util.List.of();
        dto.previewContentId = course.getPreviewContentId();
        dto.updatedAt = course.getUpdatedAt();
        if (course.getTeacher() != null) {
            dto.instructor = new Instructor(course.getTeacher().getUserId(), course.getTeacher().getFullName(),
                    course.getTeacher().getAvatarUrl(), course.getTeacher().getHeadline());
        }
        return dto;
    }

    /** W8-10: attach the server-computed stats (detail reads only). */
    public CourseResponseDto withStats(Stats stats) {
        this.stats = stats;
        return this;
    }

    public String getSubtitle() { return subtitle; }
    public String getLevel() { return level; }
    public String getLanguage() { return language; }
    public java.util.List<String> getLearningOutcomes() { return learningOutcomes; }
    public java.util.List<String> getRequirements() { return requirements; }
    public java.util.List<String> getTargetAudience() { return targetAudience; }
    public Long getPreviewContentId() { return previewContentId; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Stats getStats() { return stats; }
    public Instructor getInstructor() { return instructor; }

    public static CourseResponseDto from(Course course, long lectureCount, long completedLecturesCount) {
        CourseResponseDto dto = from(course, lectureCount);
        dto.completedLecturesCount = completedLecturesCount;
        dto.progressPercent = lectureCount > 0 ? Math.min(100.0, Math.round(((double) completedLecturesCount / lectureCount) * 100.0)) : 0.0;
        dto.completed = lectureCount > 0 && completedLecturesCount >= lectureCount;
        return dto;
    }

    public static CourseResponseDto from(Course course) {
        return from(course, 0);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Long getTeacherId() { return teacherId; }
    public String getTeacherName() { return teacherName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getThumbnail() { return thumbnail; }
    public String getStatus() { return status; }
    @com.fasterxml.jackson.annotation.JsonProperty("isPublished")
    public Boolean getIsPublished() { return isPublished; }
    public void setIsPublished(Boolean isPublished) { this.isPublished = isPublished; }
    public BigDecimal getPrice() { return price; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getLectureCount() { return lectureCount; }
    public long getCompletedLecturesCount() { return completedLecturesCount; }
    public double getProgressPercent() { return progressPercent; }
    public boolean isCompleted() { return completed; }

    public void setCompletedLecturesCount(long completedLecturesCount) { this.completedLecturesCount = completedLecturesCount; }
    public void setProgressPercent(double progressPercent) { this.progressPercent = progressPercent; }
    public void setCompleted(boolean completed) { this.completed = completed; }
}
