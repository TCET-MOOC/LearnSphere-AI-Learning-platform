package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Feedback;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * W8-06/W8-10 (NFR-03; AC-29): writes to enrolments, reviews and courses drop the public read
 * models they feed — the trending snapshot and the affected course detail — after the transaction
 * commits (immediately when there is no transaction), whichever code path writes them.
 */
@Component
public class PublicReadInvalidationListener {

    private final PublicCacheService publicCacheService;

    public PublicReadInvalidationListener(@Lazy PublicCacheService publicCacheService) {
        this.publicCacheService = publicCacheService;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    public void changed(Object entity) {
        Long courseId = courseIdOf(entity);
        Long teacherId = teacherIdOf(entity);
        afterCommit(() -> {
            if (!(entity instanceof Course)) publicCacheService.invalidateTrending();
            if (courseId != null) publicCacheService.invalidateCourse(courseId);
            if (teacherId != null) publicCacheService.invalidateInstructor(teacherId);
        });
    }

    private static Long courseIdOf(Object entity) {
        if (entity instanceof Course c) return c.getId();
        if (entity instanceof Enrollment e) return e.getCourse() == null ? null : e.getCourse().getId();
        if (entity instanceof Feedback f) return f.getCourseId();
        return null;
    }

    /** The course's teacher (read while the session is open; the id needs no proxy initialisation). */
    private static Long teacherIdOf(Object entity) {
        Course course = entity instanceof Course c ? c
                : entity instanceof Enrollment e ? e.getCourse()
                : entity instanceof Feedback f ? f.getCourse() : null;
        return course == null || course.getTeacher() == null ? null : course.getTeacher().getUserId();
    }

    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
