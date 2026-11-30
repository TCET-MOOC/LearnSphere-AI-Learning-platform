package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Dto.CourseResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Dto.LectureResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Entity.AffiliationRequest;
import com.MOOC.OnlineLearningPlatfrom.Entity.College;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.Lecture;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.AffiliationRequestRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.LectureRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Service.AuditService;
import com.MOOC.OnlineLearningPlatfrom.Service.CourseService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class CourseServiceImpl implements CourseService {

    private final CourseRepository courseRepository;
    private final LectureRepository lectureRepository;
    private final com.MOOC.OnlineLearningPlatfrom.Repository.DepartmentRepository departmentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService ownershipService;
    private final com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService publicCacheService;
    private final com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository courseContentRepository;
    private final AffiliationRequestRepository affiliationRequestRepository;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;

    @org.springframework.beans.factory.annotation.Autowired
    public CourseServiceImpl(CourseRepository courseRepository,
                             LectureRepository lectureRepository,
                             com.MOOC.OnlineLearningPlatfrom.Repository.DepartmentRepository departmentRepository,
                             JdbcTemplate jdbcTemplate,
                             com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService ownershipService,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService publicCacheService,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository courseContentRepository,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             AffiliationRequestRepository affiliationRequestRepository,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             UserAccountRepository userAccountRepository,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             AuditService auditService) {
        this.courseRepository = courseRepository;
        this.lectureRepository = lectureRepository;
        this.departmentRepository = departmentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.ownershipService = ownershipService;
        this.publicCacheService = publicCacheService;
        this.courseContentRepository = courseContentRepository;
        this.affiliationRequestRepository = affiliationRequestRepository;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
    }

    public CourseServiceImpl(CourseRepository courseRepository,
                             LectureRepository lectureRepository,
                             com.MOOC.OnlineLearningPlatfrom.Repository.DepartmentRepository departmentRepository,
                             JdbcTemplate jdbcTemplate,
                             com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService ownershipService,
                             com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService publicCacheService) {
        this(courseRepository, lectureRepository, departmentRepository, jdbcTemplate, ownershipService, publicCacheService, null, null, null, null);
    }

    public CourseServiceImpl(CourseRepository courseRepository,
                             LectureRepository lectureRepository,
                             com.MOOC.OnlineLearningPlatfrom.Repository.DepartmentRepository departmentRepository,
                             JdbcTemplate jdbcTemplate,
                             com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService ownershipService) {
        this(courseRepository, lectureRepository, departmentRepository, jdbcTemplate, ownershipService, null, null, null, null, null);
    }

    public CourseServiceImpl(CourseRepository courseRepository, LectureRepository lectureRepository, JdbcTemplate jdbcTemplate) {
        this(courseRepository, lectureRepository, null, jdbcTemplate, null, null, null, null, null, null);
    }

    @Override
    public List<CourseResponseDto> getCourses(String status, String department, Long teacherId) {
        return getCourses(status, department, teacherId, null);
    }

    private boolean isCurrentCallerAdmin() {
        org.springframework.security.core.Authentication auth = 
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails cud) {
            return cud.getRoles() != null && 
                    (cud.getRoles().contains("ADMIN") || cud.getRoles().contains("ROLE_ADMIN"));
        }
        return false;
    }

    @Override
    public List<CourseResponseDto> getCourses(String status, String department, Long teacherId, String search) {
        List<Course> courses;
        boolean isAdmin = isCurrentCallerAdmin();

        if (teacherId != null) {
            courses = courseRepository.findByTeacher_UserId(teacherId);
        } else if (status != null && department != null) {
            Long deptId = tryParseLong(department);
            Course.Status parsedStatus;
            try {
                parsedStatus = Course.Status.valueOf(status.toUpperCase());
            } catch (IllegalArgumentException e) {
                return List.of();
            }
            if (parsedStatus != Course.Status.LIVE && !isAdmin) {
                return List.of();
            }
            if (deptId != null) {
                courses = courseRepository.findByStatusAndDepartment_DepartmentId(parsedStatus, deptId);
            } else {
                courses = courseRepository.findByStatusAndDepartmentLabel(parsedStatus, department);
            }
        } else if (status != null) {
            Course.Status parsedStatus;
            try {
                parsedStatus = Course.Status.valueOf(status.toUpperCase());
            } catch (IllegalArgumentException e) {
                return List.of();
            }
            if (parsedStatus != Course.Status.LIVE && !isAdmin) {
                return List.of();
            }
            courses = courseRepository.findByStatus(parsedStatus);
        } else if (department != null) {
            Long deptId = tryParseLong(department);
            if (deptId != null) {
                courses = courseRepository.findByStatusAndDepartment_DepartmentId(Course.Status.LIVE, deptId);
            } else {
                courses = courseRepository.findByStatusAndDepartmentLabel(Course.Status.LIVE, department);
            }
        } else {
            courses = courseRepository.findByStatus(Course.Status.LIVE);
        }
        if (search != null && !search.isBlank()) {
            String[] tokens = search.toLowerCase().trim().split("\\s+");
            courses = courses.stream()
                    .filter(c -> {
                        String haystack = ((c.getTitle() != null ? c.getTitle() : "") + " "
                                 + (c.getDescription() != null ? c.getDescription() : "")).toLowerCase();
                        for (String token : tokens) {
                            if (!haystack.contains(token)) return false;
                        }
                        return true;
                    })
                    .toList();
        }
        return courses.stream()
                .map(c -> CourseResponseDto.from(c, lectureRepository.countByCourse_Id(c.getId())))
                .toList();
    }

    private Long tryParseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CourseResponseDto getCourseById(Long id) {
        Course course = getCourseEntity(id);
        if (course.getStatus() != Course.Status.LIVE) {
            boolean isStaffOrAdmin = false;
            org.springframework.security.core.Authentication auth = 
                    org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof CustomUserDetails cud) {
                boolean isAdmin = cud.getRoles() != null && 
                        (cud.getRoles().contains("ADMIN") || cud.getRoles().contains("ROLE_ADMIN"));
                boolean isOwner = course.getTeacher() != null && cud.getUser() != null &&
                        course.getTeacher().getUserId() != null && course.getTeacher().getUserId().equals(cud.getUser().getUserId());
                isStaffOrAdmin = isAdmin || isOwner;
            }
            if (!isStaffOrAdmin) {
                throw new ResourceNotFoundException("Course not found with id: " + id);
            }
        }
        return CourseResponseDto.from(course, lectureRepository.countByCourse_Id(id)).withStats(courseStats(id));
    }

    /** W8-10 (AC-27): server-computed course stats; a rating only when at least one exists. */
    private CourseResponseDto.Stats courseStats(Long courseId) {
        if (jdbcTemplate == null) return new CourseResponseDto.Stats(0, 0, 0, null, 0);
        Long enrolled = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM enrollments WHERE course_id = ? AND role = 'STUDENT'", Long.class, courseId);
        Map<String, Object> items = jdbcTemplate.queryForMap(
                "SELECT count(*) AS items, coalesce(sum(CASE WHEN cc.content_type = 'VIDEO' THEN coalesce(cc.duration_seconds, 0) ELSE 0 END), 0) AS seconds "
                        + "FROM course_content cc JOIN module m ON cc.module_id = m.module_id WHERE m.course_id = ?", courseId);
        Map<String, Object> rating = jdbcTemplate.queryForMap(
                "SELECT avg(rating) AS average, count(*) AS total FROM feedback WHERE course_id = ? AND rating IS NOT NULL", courseId);
        long ratingCount = ((Number) rating.get("total")).longValue();
        Double average = ratingCount == 0 ? null
                : Math.round(((Number) rating.get("average")).doubleValue() * 10) / 10.0;
        return new CourseResponseDto.Stats(enrolled == null ? 0 : enrolled,
                ((Number) items.get("seconds")).longValue(), ((Number) items.get("items")).longValue(), average, ratingCount);
    }

    private static final java.util.regex.Pattern LANGUAGE_TAG = java.util.regex.Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*");

    /** W8-10 (BR-28; spec §11.3): validate and apply the optional overview fields. */
    private void applyOverview(Course course, Course updates) {
        if (updates.getSubtitle() != null) {
            String subtitle = updates.getSubtitle().trim();
            if (subtitle.length() > 160) throw new BadRequestException("subtitle is limited to 160 characters.");
            course.setSubtitle(subtitle.isEmpty() ? null : subtitle);
        }
        if (updates.getLevel() != null) course.setLevel(updates.getLevel());
        if (updates.getLanguage() != null) {
            String language = updates.getLanguage().trim();
            if (language.length() > 35 || !LANGUAGE_TAG.matcher(language).matches()) {
                throw new BadRequestException("language must be a BCP-47 tag such as en or en-IN.");
            }
            course.setLanguage(language);
        }
        if (updates.getLearningOutcomes() != null) course.setLearningOutcomes(overviewList("learningOutcomes", updates.getLearningOutcomes()));
        if (updates.getRequirements() != null) course.setRequirements(overviewList("requirements", updates.getRequirements()));
        if (updates.getTargetAudience() != null) course.setTargetAudience(overviewList("targetAudience", updates.getTargetAudience()));
        if (updates.isPreviewContentIdProvided()) {
            Long previewId = updates.getPreviewContentId();
            if (previewId != null) {
                com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent content = courseContentRepository == null ? null
                        : courseContentRepository.findById(previewId).orElse(null);
                boolean ownVideo = content != null && content.getModule() != null && content.getModule().getCourse() != null
                        && course.getId().equals(content.getModule().getCourse().getId())
                        && "VIDEO".equalsIgnoreCase(content.getContentType());
                if (!ownVideo) throw new BadRequestException("previewContentId must be a VIDEO of this course.");
            }
            course.setPreviewContentId(previewId);
        }
    }

    private static List<String> overviewList(String field, List<String> values) {
        if (values.size() > 10) throw new BadRequestException(field + " is limited to 10 items.");
        List<String> out = new java.util.ArrayList<>();
        for (String value : values) {
            String item = value == null ? "" : value.trim();
            if (item.isEmpty()) throw new BadRequestException(field + " items cannot be empty.");
            if (item.length() > 160) throw new BadRequestException(field + " items are limited to 160 characters.");
            out.add(item);
        }
        return out;
    }

    @Override
    public Course getCourseEntity(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + id));
    }

    private com.MOOC.OnlineLearningPlatfrom.Entity.Department resolveDepartment(Course course) {
        if (course == null || departmentRepository == null) return null;
        if (course.getDepartment() != null && course.getDepartment().getDepartmentId() != null) {
            return departmentRepository.findById(course.getDepartment().getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + course.getDepartment().getDepartmentId()));
        }
        if (course.getDepartmentId() != null) {
            return departmentRepository.findById(course.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + course.getDepartmentId()));
        }
        if (course.getDepartmentLabel() != null && !course.getDepartmentLabel().isBlank()) {
            return departmentRepository.findByNameIgnoreCase(course.getDepartmentLabel().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with name: " + course.getDepartmentLabel()));
        }
        return null;
    }

    @Override
    public CourseResponseDto createCourse(Course course, CustomUserDetails principal) {
        boolean isAdmin = principal != null && principal.getRoles() != null &&
                (principal.getRoles().contains("ADMIN") || principal.getRoles().contains("ROLE_ADMIN"));

        UserAccount teacher = principal != null && principal.getUser() != null ? principal.getUser() : null;
        if (teacher != null && userAccountRepository != null && teacher.getUserId() != null) {
            teacher = userAccountRepository.findById(teacher.getUserId()).orElse(teacher);
        }

        boolean hasVerifiedCollege = teacher != null && teacher.getCollege() != null &&
                teacher.getCollege().getVerificationStatus() == College.VerificationStatus.VERIFIED;
        boolean hasApprovedAffiliation = teacher != null && affiliationRequestRepository != null &&
                teacher.getUserId() != null &&
                affiliationRequestRepository.existsByTeacher_UserIdAndStatus(
                        teacher.getUserId(), AffiliationRequest.Status.APPROVED);

        if (!isAdmin) {
            if (!hasVerifiedCollege || !hasApprovedAffiliation) {
                throw new AccessDeniedException("Teacher must have an approved affiliation to a verified college to create courses.");
            }
        } else {
            // Admin override
            if (teacher != null && (!hasVerifiedCollege || !hasApprovedAffiliation)) {
                if (auditService != null) {
                    auditService.record(
                            AuditService.AFFILIATION_OVERRIDE,
                            AuditService.RESOURCE_COURSE,
                            0L,
                            Map.of("teacherId", teacher.getUserId()),
                            Map.of("action", "ADMIN_COURSE_CREATE_OVERRIDE")
                    );
                }
            }
        }

        course.setTeacher(teacher != null ? teacher : (principal != null ? principal.getUser() : null));
        course.setStatus(Course.Status.DRAFT);

        com.MOOC.OnlineLearningPlatfrom.Entity.Department dept = resolveDepartment(course);
        if (dept == null) {
            throw new BadRequestException("Department is required for course creation");
        }
        course.setDepartment(dept);
        course.setDepartmentLabel(dept.getName());

        Course saved = courseRepository.save(course);
        if (publicCacheService != null) {
            publicCacheService.invalidateAllCourses();
        }
        return CourseResponseDto.from(saved, 0);
    }

    @Override
    @Transactional
    public CourseResponseDto updateCourse(Long id, Course updates, CustomUserDetails principal) {
        Course course = getCourseEntity(id);
        assertOwner(course, principal);
        applyOverview(course, updates);

        if (updates.getTitle() != null) course.setTitle(updates.getTitle());
        if (updates.getDescription() != null) course.setDescription(updates.getDescription());
        
        com.MOOC.OnlineLearningPlatfrom.Entity.Department dept = resolveDepartment(updates);
        if (dept != null) {
            course.setDepartment(dept);
            course.setDepartmentLabel(dept.getName());
        }

        if (updates.getThumbnail() != null) course.setThumbnail(updates.getThumbnail());
        if (updates.getPrice() != null) course.setPrice(updates.getPrice());
        if (updates.getStatus() != null) {
            boolean isAdmin = principal != null && principal.getRoles() != null &&
                    (principal.getRoles().contains("ADMIN") || principal.getRoles().contains("ROLE_ADMIN"));
            if (updates.getStatus() == Course.Status.LIVE && !isAdmin) {
                throw new AccessDeniedException("Course publication requires administrator approval");
            }
            course.setStatus(updates.getStatus());
        }

        Course saved = courseRepository.save(course);
        if (publicCacheService != null) {
            publicCacheService.invalidateCourse(id);
        }
        return CourseResponseDto.from(saved, lectureRepository.countByCourse_Id(id));
    }

    @Override
    @Transactional
    public void deleteCourse(Long id, CustomUserDetails principal) {
        Course course = getCourseEntity(id);
        assertOwner(course, principal);

        Course.Status before = course.getStatus();
        course.setStatus(Course.Status.ARCHIVED);
        courseRepository.save(course);
        auditStatusChange(id, before, Course.Status.ARCHIVED);
        if (publicCacheService != null) {
            publicCacheService.invalidateCourse(id);
        }
    }

    @Override
    @Transactional
    public CourseResponseDto restoreCourse(Long id, CustomUserDetails principal) {
        Course course = getCourseEntity(id);
        assertOwner(course, principal);

        if (course.getStatus() != Course.Status.ARCHIVED) {
            throw new BadRequestException("Course is not archived");
        }

        course.setStatus(Course.Status.DRAFT);
        Course saved = courseRepository.save(course);
        auditStatusChange(id, Course.Status.ARCHIVED, Course.Status.DRAFT);
        if (publicCacheService != null) {
            publicCacheService.invalidateCourse(id);
        }
        return CourseResponseDto.from(saved, lectureRepository.countByCourse_Id(id));
    }

    /** H-02 (W2-03): archive and restore are audited like the admin status change. */
    private void auditStatusChange(Long courseId, Course.Status before, Course.Status after) {
        if (auditService != null) {
            auditService.record(
                    AuditService.COURSE_STATUS_CHANGED,
                    AuditService.RESOURCE_COURSE,
                    courseId,
                    Map.of("status", before != null ? before.name() : "UNKNOWN"),
                    Map.of("status", after.name()));
        }
    }

    @Override
    public List<LectureResponseDto> getLectures(Long courseId) {
        // ensure course exists
        getCourseEntity(courseId);
        List<com.MOOC.OnlineLearningPlatfrom.Entity.Lecture> lectures = lectureRepository.findByCourse_IdOrderByNumberAsc(courseId);
        // H-03: one statement for every lecture's canonical content id (was one per lecture).
        Map<Long, Long> contentIdByLecture = new java.util.HashMap<>();
        if (courseContentRepository != null && !lectures.isEmpty()) {
            for (com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent c : courseContentRepository.findByLegacyLectureIdIn(
                    lectures.stream().map(com.MOOC.OnlineLearningPlatfrom.Entity.Lecture::getId).toList())) {
                contentIdByLecture.put(c.getLegacyLectureId(), c.getContentId());
            }
        }
        return lectures.stream()
                .map(lecture -> LectureResponseDto.from(lecture, contentIdByLecture.get(lecture.getId())))
                .toList();
    }

    @Override
    public LectureResponseDto getLectureById(Long lectureId) {
        Lecture lecture = getLectureEntity(lectureId);
        Long contentId = null;
        if (courseContentRepository != null) {
            contentId = courseContentRepository.findByLegacyLectureId(lecture.getId())
                    .map(com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent::getContentId)
                    .orElse(null);
        }
        return LectureResponseDto.from(lecture, contentId);
    }

    @Override
    public Lecture getLectureEntity(Long lectureId) {
        return lectureRepository.findById(lectureId)
                .orElseThrow(() -> new ResourceNotFoundException("Lecture not found with id: " + lectureId));
    }

    @Override
    public LectureResponseDto addLecture(Long courseId, Lecture lecture, CustomUserDetails principal) {
        throw new BadRequestException("Legacy lecture authoring is retired (A-05). Please author curriculum via /api/courses/{id}/modules and /api/modules/{id}/contents.");
    }

    @Override
    public List<LectureResponseDto> addLecturesBulk(Long courseId, List<Lecture> lectures, CustomUserDetails principal) {
        throw new BadRequestException("Legacy bulk lecture authoring is retired (A-05). Please author curriculum via /api/courses/{id}/modules and /api/modules/{id}/contents.");
    }

    @Override
    public LectureResponseDto updateLecture(Long lectureId, Lecture updates, CustomUserDetails principal) {
        throw new BadRequestException("Legacy lecture modification is retired (A-05). Please edit curriculum via /api/contents/{id}.");
    }

    @Override
    public void deleteLecture(Long lectureId, CustomUserDetails principal) {
        throw new BadRequestException("Legacy lecture deletion is retired (A-05). Please delete curriculum via /api/contents/{id}.");
    }

    private void assertOwner(Course course, CustomUserDetails principal) {
        if (ownershipService != null) {
            ownershipService.requireCourseStaff(course.getId(), principal);
            return;
        }
        if (principal == null || principal.getUser() == null) {
            return;
        }
        boolean isAdmin = principal.getRoles() != null && 
                (principal.getRoles().contains("ADMIN") || principal.getRoles().contains("ROLE_ADMIN"));
        if (isAdmin) {
            return;
        }
        if (course.getTeacher() != null && course.getTeacher().getUserId() != null && principal.getUser().getUserId() != null) {
            if (course.getTeacher().getUserId().equals(principal.getUser().getUserId())) {
                return;
            }
        }
        if (course.getTeacher() != null && course.getTeacher().getEmail() != null && principal.getUsername() != null) {
            if (course.getTeacher().getEmail().equalsIgnoreCase(principal.getUsername())) {
                return;
            }
        }
        throw new ResourceNotFoundException("Course not found with id: " + course.getId());
    }
}
