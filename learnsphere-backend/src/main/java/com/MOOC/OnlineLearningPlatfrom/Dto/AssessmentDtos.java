package com.MOOC.OnlineLearningPlatfrom.Dto;

import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.StudentAnswer;
import com.MOOC.OnlineLearningPlatfrom.Entity.Test;
import com.MOOC.OnlineLearningPlatfrom.Entity.TestAttempt;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Holds all the small, purpose-built DTOs used by the Assessments (tests/quizzes) feature.
 * Kept in one file since each one is a handful of fields with no independent lifecycle.
 */
public class AssessmentDtos {

    // Lightweight summary for list views — no questions, no leaking other students' attempts.
    public static class TestSummaryDto {
        private Long id;
        private Long courseId;
        private String courseTitle;
        private Long lectureId;
        private Long contentId;
        private String title;
        private Integer durationMinutes;
        private Boolean isRemedial;
        private int questionCount;
        private LocalDateTime scheduledAt;
        private String placement;
        private Boolean requiredForCompletion;
        private BigDecimal passThreshold;
        private Integer maxAttempts;

        public static TestSummaryDto from(Test test) {
            return from(test, test.getQuestions() != null ? test.getQuestions().size() : 0);
        }

        /** H-03: with a pre-computed question count, so a list does not load every test's questions. */
        public static TestSummaryDto from(Test test, int questionCount) {
            TestSummaryDto dto = new TestSummaryDto();
            dto.id = test.getTestId();
            if (test.getCourse() != null) {
                dto.courseId = test.getCourse().getId();
                dto.courseTitle = test.getCourse().getTitle();
            }
            if (test.getLecture() != null) {
                dto.lectureId = test.getLecture().getId();
            }
            if (test.getContent() != null) {
                dto.contentId = test.getContent().getContentId();
            }
            dto.title = test.getTitle();
            dto.durationMinutes = test.getDurationMinutes();
            dto.isRemedial = test.getIsRemedial();
            dto.questionCount = questionCount;
            dto.scheduledAt = test.getScheduledAt();
            dto.placement = test.getPlacement();
            dto.requiredForCompletion = test.getRequiredForCompletion();
            dto.passThreshold = test.getPassThreshold();
            dto.maxAttempts = test.getMaxAttempts();
            return dto;
        }

        public Long getId() { return id; }
        public Long getCourseId() { return courseId; }
        public String getCourseTitle() { return courseTitle; }
        public Long getLectureId() { return lectureId; }
        public Long getContentId() { return contentId; }
        public String getTitle() { return title; }
        public Integer getDurationMinutes() { return durationMinutes; }
        public Boolean getIsRemedial() { return isRemedial; }
        public int getQuestionCount() { return questionCount; }
        public LocalDateTime getScheduledAt() { return scheduledAt; }
        public String getPlacement() { return placement; }
        public Boolean getRequiredForCompletion() { return requiredForCompletion; }
        public BigDecimal getPassThreshold() { return passThreshold; }
        public Integer getMaxAttempts() { return maxAttempts; }
    }

    // Student-facing question — never exposes correctAnswer.
    public static class QuestionDto {
        private Long questionId;
        private String body;
        private String questionType;
        private BigDecimal marks;
        private List<String> options;

        public static QuestionDto from(Question q) {
            QuestionDto dto = new QuestionDto();
            dto.questionId = q.getQuestionId();
            dto.body = q.getBody();
            dto.questionType = q.getQuestionType();
            dto.marks = q.getMarks();
            dto.options = q.getOptions();
            return dto;
        }

        public Long getQuestionId() { return questionId; }
        public String getBody() { return body; }
        public String getQuestionType() { return questionType; }
        public BigDecimal getMarks() { return marks; }
        public List<String> getOptions() { return options; }
    }

    // Full test detail including questions (student-safe).
    public static class TestDetailDto {
        private Long id;
        private Long courseId;
        private Long lectureId;
        private Long contentId;
        private String title;
        private Integer durationMinutes;
        private String securityPolicy;
        private Boolean isRemedial;
        private LocalDateTime scheduledAt;
        private String placement;
        private Boolean requiredForCompletion;
        private BigDecimal passThreshold;
        private Integer maxAttempts;
        private List<QuestionDto> questions;

        public static TestDetailDto from(Test test) {
            TestDetailDto dto = new TestDetailDto();
            dto.id = test.getTestId();
            dto.courseId = test.getCourse() != null ? test.getCourse().getId() : null;
            dto.lectureId = test.getLecture() != null ? test.getLecture().getId() : null;
            dto.contentId = test.getContent() != null ? test.getContent().getContentId() : null;
            dto.title = test.getTitle();
            dto.durationMinutes = test.getDurationMinutes();
            dto.securityPolicy = test.getSecurityPolicy();
            dto.isRemedial = test.getIsRemedial();
            dto.scheduledAt = test.getScheduledAt();
            dto.placement = test.getPlacement();
            dto.requiredForCompletion = test.getRequiredForCompletion();
            dto.passThreshold = test.getPassThreshold();
            dto.maxAttempts = test.getMaxAttempts();
            dto.questions = test.getQuestions() != null
                    ? test.getQuestions().stream().map(QuestionDto::from).toList()
                    : List.of();
            return dto;
        }

        public Long getId() { return id; }
        public Long getCourseId() { return courseId; }
        public Long getLectureId() { return lectureId; }
        public Long getContentId() { return contentId; }
        public String getTitle() { return title; }
        public Integer getDurationMinutes() { return durationMinutes; }
        public String getSecurityPolicy() { return securityPolicy; }
        public Boolean getIsRemedial() { return isRemedial; }
        public LocalDateTime getScheduledAt() { return scheduledAt; }
        public String getPlacement() { return placement; }
        public Boolean getRequiredForCompletion() { return requiredForCompletion; }
        public BigDecimal getPassThreshold() { return passThreshold; }
        public Integer getMaxAttempts() { return maxAttempts; }
        public List<QuestionDto> getQuestions() { return questions; }
    }

    // Attempt summary — returned by start/answer calls.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AttemptDto {
        private Long attemptId;
        private Long testId;
        private String status;
        private BigDecimal score;
        private LocalDateTime attemptedAt;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;

        public static AttemptDto from(TestAttempt attempt) {
            AttemptDto dto = new AttemptDto();
            dto.attemptId = attempt.getAttemptId();
            dto.testId = attempt.getTest() != null ? attempt.getTest().getTestId() : null;
            dto.status = attempt.getStatus();
            dto.score = attempt.getScore();
            dto.attemptedAt = attempt.getAttemptedAt();
            dto.startedAt = attempt.getStartedAt() != null ? attempt.getStartedAt() : attempt.getAttemptedAt();
            dto.completedAt = attempt.getCompletedAt();
            return dto;
        }

        public Long getAttemptId() { return attemptId; }
        public Long getTestId() { return testId; }
        public String getStatus() { return status; }
        public BigDecimal getScore() { return score; }
        public LocalDateTime getAttemptedAt() { return attemptedAt; }
        public LocalDateTime getStartedAt() { return startedAt; }
        public LocalDateTime getCompletedAt() { return completedAt; }
    }

    // Per-question review row: what was asked, the correct answer (only when completed), what the student answered, marks awarded.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AnswerReviewDto {
        private Long questionId;
        private String questionBody;
        private String questionType;
        private BigDecimal marks;
        private List<String> options;
        private String correctAnswer;
        private String studentAnswer;
        private BigDecimal marksAwarded;

        public static AnswerReviewDto from(StudentAnswer answer) {
            boolean isCompleted = answer.getAttempt() != null && "COMPLETED".equalsIgnoreCase(answer.getAttempt().getStatus());
            return from(answer, isCompleted);
        }

        public static AnswerReviewDto from(StudentAnswer answer, boolean isCompleted) {
            AnswerReviewDto dto = new AnswerReviewDto();
            Question q = answer.getQuestion();
            if (q != null) {
                dto.questionId = q.getQuestionId();
                dto.questionBody = q.getBody();
                dto.questionType = q.getQuestionType();
                dto.marks = q.getMarks();
                dto.options = q.getOptions();
                if (isCompleted) {
                    dto.correctAnswer = q.getCorrectAnswer();
                } else {
                    dto.correctAnswer = null;
                }
            }
            dto.studentAnswer = answer.getAnswerText();
            dto.marksAwarded = isCompleted ? answer.getMarksAwarded() : null;
            return dto;
        }

        public Long getQuestionId() { return questionId; }
        public String getQuestionBody() { return questionBody; }
        public String getQuestionType() { return questionType; }
        public BigDecimal getMarks() { return marks; }
        public List<String> getOptions() { return options; }
        public String getCorrectAnswer() { return correctAnswer; }
        public String getStudentAnswer() { return studentAnswer; }
        public BigDecimal getMarksAwarded() { return marksAwarded; }
    }

    // Full review for a completed (or in-progress) attempt.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AttemptReviewDto {
        private Long attemptId;
        private Long testId;
        private String testTitle;
        private String status;
        private BigDecimal score;
        private BigDecimal maxScore;
        private Boolean isRemedial;
        private LocalDateTime attemptedAt;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;
        private List<AnswerReviewDto> answers;

        public static AttemptReviewDto from(TestAttempt attempt) {
            AttemptReviewDto dto = new AttemptReviewDto();
            dto.attemptId = attempt.getAttemptId();
            Test test = attempt.getTest();
            if (test != null) {
                dto.testId = test.getTestId();
                dto.testTitle = test.getTitle();
                dto.isRemedial = test.getIsRemedial();
                dto.maxScore = test.getQuestions() != null
                        ? test.getQuestions().stream()
                                .map(q -> q.getMarks() != null ? q.getMarks() : BigDecimal.ZERO)
                                .reduce(BigDecimal.ZERO, BigDecimal::add)
                        : BigDecimal.ZERO;
            }
            dto.status = attempt.getStatus();
            boolean isFinalized = "COMPLETED".equalsIgnoreCase(attempt.getStatus()) || "ABANDONED".equalsIgnoreCase(attempt.getStatus());
            dto.score = isFinalized ? attempt.getScore() : null;
            dto.attemptedAt = attempt.getAttemptedAt();
            dto.startedAt = attempt.getStartedAt() != null ? attempt.getStartedAt() : attempt.getAttemptedAt();
            dto.completedAt = attempt.getCompletedAt();
            dto.answers = attempt.getStudentAnswers() != null
                    ? attempt.getStudentAnswers().stream().map(a -> AnswerReviewDto.from(a, isFinalized)).toList()
                    : List.of();
            return dto;
        }

        public Long getAttemptId() { return attemptId; }
        public Long getTestId() { return testId; }
        public String getTestTitle() { return testTitle; }
        public String getStatus() { return status; }
        public BigDecimal getScore() { return score; }
        public BigDecimal getMaxScore() { return maxScore; }
        public Boolean getIsRemedial() { return isRemedial; }
        public LocalDateTime getAttemptedAt() { return attemptedAt; }
        public LocalDateTime getStartedAt() { return startedAt; }
        public LocalDateTime getCompletedAt() { return completedAt; }
        public List<AnswerReviewDto> getAnswers() { return answers; }
    }
}
