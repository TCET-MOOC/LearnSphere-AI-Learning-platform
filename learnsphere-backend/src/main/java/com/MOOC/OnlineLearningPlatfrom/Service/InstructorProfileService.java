package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.AffiliationRequest;
import com.MOOC.OnlineLearningPlatfrom.Entity.College;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * W8-12 (A-29; A-23; A-24; BR-28; AC-26, AC-27): the public instructor profile. Only a user with
 * the TEACHER role, ACTIVE, and at least one LIVE course has one; anyone else is the same
 * not-found as an unknown id. Public fields only; the college only for an APPROVED affiliation to
 * a VERIFIED college; aggregates over LIVE courses.
 */
@Service
public class InstructorProfileService {

    public record Stats(long liveCourses, long studentsTaught, Double ratingAverage, long ratingCount) {}

    public record CourseCard(Long id, String title, String subtitle, String thumbnail, String level,
                             BigDecimal price, String department) {}

    public record Profile(Long id, String name, String avatarUrl, String headline, String bio, String department,
                          String college, Stats stats, List<CourseCard> courses) {}

    private final EntityManager em;

    public InstructorProfileService(EntityManager em) {
        this.em = em;
    }

    @Transactional(readOnly = true)
    public Profile profile(Long teacherId) {
        UserAccount teacher = teacherId == null ? null : em.find(UserAccount.class, teacherId);
        if (teacher == null || teacher.getStatus() != UserAccount.Status.ACTIVE || !isTeacher(teacherId)) {
            throw notFound();
        }
        List<Course> live = em.createQuery(
                        "select c from Course c left join fetch c.department where c.teacher.userId = :t and c.status = :live "
                                + "order by c.id desc", Course.class)
                .setParameter("t", teacherId).setParameter("live", Course.Status.LIVE).getResultList();
        if (live.isEmpty()) throw notFound();

        Long students = em.createQuery(
                        "select count(distinct e.userId) from Enrollment e where e.course.teacher.userId = :t "
                                + "and e.course.status = :live and e.role = 'STUDENT'", Long.class)
                .setParameter("t", teacherId).setParameter("live", Course.Status.LIVE).getSingleResult();
        Object[] rating = em.createQuery(
                        "select avg(f.rating), count(f) from Feedback f where f.course.teacher.userId = :t "
                                + "and f.course.status = :live and f.rating is not null", Object[].class)
                .setParameter("t", teacherId).setParameter("live", Course.Status.LIVE).getSingleResult();
        long ratingCount = ((Number) rating[1]).longValue();
        Double average = ratingCount == 0 ? null : Math.round(((Number) rating[0]).doubleValue() * 10) / 10.0;

        List<String> colleges = em.createQuery(
                        "select a.claimedCollege.name from AffiliationRequest a where a.teacher.userId = :t "
                                + "and a.status = :approved and a.claimedCollege.verificationStatus = :verified order by a.id desc",
                        String.class)
                .setParameter("t", teacherId)
                .setParameter("approved", AffiliationRequest.Status.APPROVED)
                .setParameter("verified", College.VerificationStatus.VERIFIED)
                .setMaxResults(1).getResultList();

        List<CourseCard> cards = live.stream().map(c -> new CourseCard(c.getId(), c.getTitle(), c.getSubtitle(),
                c.getThumbnail(), c.getLevel() == null ? null : c.getLevel().name(), c.getPrice(),
                c.getDepartment() != null ? c.getDepartment().getName() : c.getDepartmentLabel())).toList();

        return new Profile(teacher.getUserId(), teacher.getFullName(), teacher.getAvatarUrl(), teacher.getHeadline(),
                teacher.getBio(), teacher.getDepartment() == null ? null : teacher.getDepartment().getName(),
                colleges.isEmpty() ? null : colleges.get(0),
                new Stats(live.size(), students == null ? 0 : students, average, ratingCount), cards);
    }

    private boolean isTeacher(Long userId) {
        Long n = em.createQuery("select count(ur) from UserRole ur where ur.user.userId = :u and upper(ur.role.name) = 'TEACHER'",
                Long.class).setParameter("u", userId).getSingleResult();
        return n != null && n > 0;
    }

    /** Same body for every ineligible or unknown id (no enumeration, AC-26). */
    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Instructor not found");
    }
}
