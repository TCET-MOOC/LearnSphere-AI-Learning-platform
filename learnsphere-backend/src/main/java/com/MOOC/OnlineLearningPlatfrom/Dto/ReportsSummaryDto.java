package com.MOOC.OnlineLearningPlatfrom.Dto;

import java.math.BigDecimal;
import java.util.Map;

/** Real aggregate platform snapshot for the admin "Reports" screen / CSV export. */
public class ReportsSummaryDto {
    private long totalUsers;
    private Map<String, Long> usersByRole;
    private long totalCourses;
    private Map<String, Long> coursesByStatus;
    private BigDecimal totalRevenue;
    private long totalCertificatesIssued;
    private long flaggedContentPending;
    // W8-07: ledger and canonical-progress analytics.
    private java.util.List<com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService.MonthRevenue> monthlyRevenue = java.util.List.of();
    private long enrolments;
    private long completedEnrolments;
    private double completionRate;
    private long atRiskLearners;
    private java.util.List<com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService.CoursePerformance> coursePerformance = java.util.List.of();

    public ReportsSummaryDto(long totalUsers, Map<String, Long> usersByRole, long totalCourses,
                              Map<String, Long> coursesByStatus, BigDecimal totalRevenue,
                              long totalCertificatesIssued, long flaggedContentPending) {
        this.totalUsers = totalUsers;
        this.usersByRole = usersByRole;
        this.totalCourses = totalCourses;
        this.coursesByStatus = coursesByStatus;
        this.totalRevenue = totalRevenue;
        this.totalCertificatesIssued = totalCertificatesIssued;
        this.flaggedContentPending = flaggedContentPending;
    }

    public long getTotalUsers() { return totalUsers; }
    public Map<String, Long> getUsersByRole() { return usersByRole; }
    public long getTotalCourses() { return totalCourses; }
    public Map<String, Long> getCoursesByStatus() { return coursesByStatus; }
    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public long getTotalCertificatesIssued() { return totalCertificatesIssued; }
    public long getFlaggedContentPending() { return flaggedContentPending; }

    /** W8-07: attach the analytics (course performance capped at the top 50 by enrolments). */
    public ReportsSummaryDto withAnalytics(com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService.Analytics a) {
        this.monthlyRevenue = a.monthlyRevenue();
        this.enrolments = a.enrolments();
        this.completedEnrolments = a.completedEnrolments();
        this.completionRate = a.completionRate();
        this.atRiskLearners = a.atRisk().size();
        this.coursePerformance = a.courses().subList(0, Math.min(50, a.courses().size()));
        return this;
    }

    public java.util.List<com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService.MonthRevenue> getMonthlyRevenue() { return monthlyRevenue; }
    public long getEnrolments() { return enrolments; }
    public long getCompletedEnrolments() { return completedEnrolments; }
    public double getCompletionRate() { return completionRate; }
    public long getAtRiskLearners() { return atRiskLearners; }
    public java.util.List<com.MOOC.OnlineLearningPlatfrom.Service.LearningAnalyticsService.CoursePerformance> getCoursePerformance() { return coursePerformance; }
}
