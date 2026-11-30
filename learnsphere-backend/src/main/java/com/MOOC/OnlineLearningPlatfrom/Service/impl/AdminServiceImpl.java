package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Dto.AffiliationRequestResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Dto.CollegeResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Entity.AffiliationRequest;
import com.MOOC.OnlineLearningPlatfrom.Entity.College;
import com.MOOC.OnlineLearningPlatfrom.Entity.Role;
import com.MOOC.OnlineLearningPlatfrom.Entity.RoleVocabulary;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserRole;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.AffiliationRequestRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CollegeRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.RoleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserRoleRepository;
import com.MOOC.OnlineLearningPlatfrom.Service.AdminService;
import com.MOOC.OnlineLearningPlatfrom.Service.AuditService;
import com.MOOC.OnlineLearningPlatfrom.Service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class AdminServiceImpl implements AdminService {

    private final CollegeRepository collegeRepository;
    private final UserRoleRepository userRoleRepository;
    private final AffiliationRequestRepository affiliationRequestRepository;
    private final CourseRepository courseRepository;
    private final RoleRepository roleRepository;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public AdminServiceImpl(CollegeRepository collegeRepository,
                             UserRoleRepository userRoleRepository,
                             AffiliationRequestRepository affiliationRequestRepository,
                             CourseRepository courseRepository,
                             RoleRepository roleRepository,
                             UserAccountRepository userAccountRepository,
                             AuditService auditService,
                             NotificationService notificationService) {
        this.collegeRepository = collegeRepository;
        this.userRoleRepository = userRoleRepository;
        this.affiliationRequestRepository = affiliationRequestRepository;
        this.courseRepository = courseRepository;
        this.roleRepository = roleRepository;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Override
    public List<CollegeResponseDto> getAllColleges() {
        return collegeRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public CollegeResponseDto createCollege(College college) {
        college.setVerificationStatus(College.VerificationStatus.PENDING);
        College saved = collegeRepository.save(college);
        return toDto(saved);
    }

    @Override
    @Transactional
    public void verifyCollege(Long collegeId) {
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found with id: " + collegeId));
        College.VerificationStatus oldStatus = college.getVerificationStatus();
        college.setVerificationStatus(College.VerificationStatus.VERIFIED);
        collegeRepository.save(college);

        if (auditService != null) {
            auditService.record(
                    AuditService.COLLEGE_STATUS_CHANGED,
                    AuditService.RESOURCE_COLLEGE,
                    collegeId,
                    Map.of("verificationStatus", oldStatus != null ? oldStatus.name() : "UNKNOWN"),
                    Map.of("verificationStatus", College.VerificationStatus.VERIFIED.name())
            );
        }
    }

    @Override
    @Transactional
    public void rejectCollege(Long collegeId) {
        College college = collegeRepository.findById(collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("College not found with id: " + collegeId));
        College.VerificationStatus oldStatus = college.getVerificationStatus();
        college.setVerificationStatus(College.VerificationStatus.REJECTED);
        collegeRepository.save(college);

        if (auditService != null) {
            auditService.record(
                    AuditService.COLLEGE_STATUS_CHANGED,
                    AuditService.RESOURCE_COLLEGE,
                    collegeId,
                    Map.of("verificationStatus", oldStatus != null ? oldStatus.name() : "UNKNOWN"),
                    Map.of("verificationStatus", College.VerificationStatus.REJECTED.name())
            );
        }
    }

    @Override
    public List<AffiliationRequestResponseDto> getAffiliationRequests() {
        return affiliationRequestRepository.findAll().stream()
                .filter(r -> r.getStatus() == AffiliationRequest.Status.PENDING)
                .map(AffiliationRequestResponseDto::from)
                .toList();
    }

    @Override
    @Transactional
    public void approveAffiliation(Long requestId) {
        AffiliationRequest request = affiliationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliation request not found with id: " + requestId));
        requirePending(request);
        request.setStatus(AffiliationRequest.Status.APPROVED);
        UserAccount teacher = request.getTeacher();
        teacher.setCollege(request.getClaimedCollege());
        userAccountRepository.save(teacher);

        Role teacherRole = roleRepository.findByName(RoleVocabulary.TEACHER);
        if (teacherRole != null && userRoleRepository.findByUser_UserIdAndRole_RoleId(teacher.getUserId(), teacherRole.getRoleId()).isEmpty()) {
            UserRole userRole = new UserRole();
            userRole.setUser(teacher);
            userRole.setRole(teacherRole);
            userRoleRepository.save(userRole);
            if (auditService != null) {
                auditService.record(
                        AuditService.USER_ROLE_ASSIGNED,
                        AuditService.RESOURCE_USER,
                        teacher.getUserId(),
                        AuditService.snapshot("role", "STUDENT"),
                        AuditService.snapshot("role", "TEACHER", "affiliationRequestId", requestId)
                );
            }
        }

        affiliationRequestRepository.save(request);

        if (notificationService != null && teacher != null) {
            String collegeName = request.getClaimedCollege() != null ? request.getClaimedCollege().getName() : "college";
            notificationService.create(
                    teacher,
                    "Affiliation Approved",
                    "Your affiliation request for " + collegeName + " has been approved.",
                    "AFFILIATION"
            );
        }

        if (auditService != null) {
            auditService.record(
                    AuditService.AFFILIATION_APPROVED,
                    AuditService.RESOURCE_AFFILIATION,
                    requestId,
                    Map.of("status", "PENDING"),
                    Map.of("status", "APPROVED", "teacherId", teacher != null ? teacher.getUserId() : null)
            );
        }
    }

    /** H-02 (PLAN §6.5): PENDING -> APPROVED | REJECTED only; a decided request is final. */
    private static void requirePending(AffiliationRequest request) {
        if (request.getStatus() != AffiliationRequest.Status.PENDING) {
            throw new com.MOOC.OnlineLearningPlatfrom.Exception.ConflictException(
                    "Affiliation request is already " + request.getStatus());
        }
    }

    @Override
    @Transactional
    public void rejectAffiliation(Long requestId) {
        AffiliationRequest request = affiliationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliation request not found with id: " + requestId));
        requirePending(request);
        request.setStatus(AffiliationRequest.Status.REJECTED);
        affiliationRequestRepository.save(request);

        if (notificationService != null && request.getTeacher() != null) {
            String collegeName = request.getClaimedCollege() != null ? request.getClaimedCollege().getName() : "college";
            notificationService.create(
                    request.getTeacher(),
                    "Affiliation Rejected",
                    "Your affiliation request for " + collegeName + " was not approved.",
                    "AFFILIATION"
            );
        }

        if (auditService != null) {
            auditService.record(
                    AuditService.AFFILIATION_REJECTED,
                    AuditService.RESOURCE_AFFILIATION,
                    requestId,
                    Map.of("status", "PENDING"),
                    Map.of("status", "REJECTED")
            );
        }
    }

    private CollegeResponseDto toDto(College college) {
        long students = userRoleRepository.countByRole_NameAndUser_College_Id("STUDENT", college.getId());
        long teachers = userRoleRepository.countByRole_NameAndUser_College_Id("TEACHER", college.getId());
        long courses = courseRepository.countByTeacher_College_Id(college.getId());
        return CollegeResponseDto.from(college, students, teachers, courses);
    }
}
