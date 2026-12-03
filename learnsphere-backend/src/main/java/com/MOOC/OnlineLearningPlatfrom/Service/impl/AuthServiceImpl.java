package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Dto.AuthDtos;
import com.MOOC.OnlineLearningPlatfrom.Dto.AuthDtos.*;
import com.MOOC.OnlineLearningPlatfrom.Dto.UserResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Entity.*;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ConflictException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.*;
import com.MOOC.OnlineLearningPlatfrom.Security.JwtService;
import com.MOOC.OnlineLearningPlatfrom.Service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserAccountRepository userAccountRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final CollegeRepository collegeRepository;
    private final DepartmentRepository departmentRepository;
    private final AffiliationRequestRepository affiliationRequestRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final com.MOOC.OnlineLearningPlatfrom.Service.RefreshTokenService refreshTokenService;

    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                            UserRoleRepository userRoleRepository,
                            RoleRepository roleRepository,
                            CollegeRepository collegeRepository,
                            DepartmentRepository departmentRepository,
                            AffiliationRequestRepository affiliationRequestRepository,
                            PasswordResetTokenRepository passwordResetTokenRepository,
                            PasswordEncoder passwordEncoder,
                            JwtService jwtService,
                            AuthenticationManager authenticationManager) {
        this(userAccountRepository, userRoleRepository, roleRepository, collegeRepository,
                departmentRepository, affiliationRequestRepository, passwordResetTokenRepository,
                passwordEncoder, jwtService, authenticationManager, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public AuthServiceImpl(UserAccountRepository userAccountRepository,
                            UserRoleRepository userRoleRepository,
                            RoleRepository roleRepository,
                            CollegeRepository collegeRepository,
                            DepartmentRepository departmentRepository,
                            AffiliationRequestRepository affiliationRequestRepository,
                            PasswordResetTokenRepository passwordResetTokenRepository,
                            PasswordEncoder passwordEncoder,
                            JwtService jwtService,
                            AuthenticationManager authenticationManager,
                            com.MOOC.OnlineLearningPlatfrom.Service.RefreshTokenService refreshTokenService) {
        this.userAccountRepository = userAccountRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.collegeRepository = collegeRepository;
        this.departmentRepository = departmentRepository;
        this.affiliationRequestRepository = affiliationRequestRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.refreshTokenService = refreshTokenService;
    }

    private static final java.util.regex.Pattern PASSWORD_PATTERN =
            java.util.regex.Pattern.compile(AuthDtos.PASSWORD_REGEX);

    private void validatePassword(String password) {
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BadRequestException(AuthDtos.PASSWORD_ERROR_MSG);
        }
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        validatePassword(request.getPassword());
        if (userAccountRepository.findByEmail(request.getEmail()) != null) {
            throw new BadRequestException("An account with this email already exists");
        }
        if (request.getRole() != null && !request.getRole().isBlank()) {
            String trimmedRole = request.getRole().trim();
            if (RoleVocabulary.ADMIN.equalsIgnoreCase(trimmedRole)) {
                throw new BadRequestException("ADMIN accounts cannot be self-registered");
            }
            if (!RoleVocabulary.isValid(trimmedRole)) {
                throw new BadRequestException("Unknown role: " + trimmedRole);
            }
        }
        String roleName = RoleVocabulary.STUDENT;
        Role role = roleRepository.findByName(roleName);
        if (role == null) {
            throw new BadRequestException("Unknown role: " + roleName);
        }

        UserAccount user = new UserAccount();
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        if (request.getCollegeId() != null) {
            College college = collegeRepository.findById(request.getCollegeId())
                    .orElseThrow(() -> new ResourceNotFoundException("College not found with id: " + request.getCollegeId()));
            if (college.getVerificationStatus() != College.VerificationStatus.VERIFIED) {
                throw new BadRequestException("Only verified colleges can be linked");
            }
            user.setCollege(college);
        }
        if (request.getDepartmentId() != null) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.getDepartmentId()));
            user.setDepartment(department);
        }
        user = userAccountRepository.save(user);

        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(role);
        userRoleRepository.save(userRole);

        Long deptId = user.getDepartment() != null ? user.getDepartment().getDepartmentId() : null;
        String token = jwtService.generateToken(user.getEmail(), user.getUserId(), List.of(roleName), deptId);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);
        return new AuthResponse(token, refreshToken.getToken(), UserResponseDto.from(user, List.of(roleName)));
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        validatePassword(request.getPassword());
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Invalid email or password");
        }

        UserAccount user = userAccountRepository.findByEmail(request.getEmail());
        if (user == null || user.getStatus() == UserAccount.Status.BLACKLISTED) {
            throw new BadCredentialsException("Invalid email or password");
        }
        user.setLastActiveAt(LocalDateTime.now());
        userAccountRepository.save(user);

        List<String> roles = rolesOf(user);
        Long deptId = user.getDepartment() != null ? user.getDepartment().getDepartmentId() : null;
        String token = jwtService.generateToken(user.getEmail(), user.getUserId(), roles, deptId);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);
        return new AuthResponse(token, refreshToken.getToken(), UserResponseDto.from(user, roles));
    }

    @Override
    public UserResponseDto currentUser(String email) {
        UserAccount user = userAccountRepository.findByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User not found");
        }
        return UserResponseDto.from(user, rolesOf(user));
    }

    @Override
    @Transactional
    public String forgotPassword(ForgotPasswordRequest request) {
        UserAccount user = userAccountRepository.findByEmail(request.getEmail());
        if (user == null) {
            // Do not leak whether the email exists.
            return null;
        }
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setToken(UUID.randomUUID().toString());
        resetToken.setExpiresAt(LocalDateTime.now().plusHours(1));
        passwordResetTokenRepository.save(resetToken);
        // The reset token is returned to the caller; never write it to the logs.
        log.info("Password reset requested for {}.", user.getEmail());
        return resetToken.getToken();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        validatePassword(request.getNewPassword());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(request.getToken());
        if (resetToken == null || resetToken.isUsed() || resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This reset link is invalid or has expired");
        }
        UserAccount user = resetToken.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userAccountRepository.save(user);
        // H-06: a reset ends every existing session (a stolen refresh cookie must not outlive it).
        refreshTokenService.revokeAllForUser(user.getUserId());
        resetToken.setUsed(true);
        passwordResetTokenRepository.save(resetToken);
    }

    @Override
    @Transactional
    public UserResponseDto verifyCollege(String email, VerifyCollegeRequest request) {
        UserAccount user = userAccountRepository.findByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User not found");
        }
        if (request == null || request.getCollegeId() == null) {
            throw new BadRequestException("College id is required");
        }
        College college = collegeRepository.findById(request.getCollegeId())
                .orElseThrow(() -> new ResourceNotFoundException("College not found with id: " + request.getCollegeId()));

        if (college.getVerificationStatus() != College.VerificationStatus.VERIFIED) {
            throw new BadRequestException("College must be verified to submit an affiliation request");
        }

        List<String> roles = rolesOf(user);
        boolean isTeacherApplication = (request.getIdDocumentUrl() != null && !request.getIdDocumentUrl().isBlank())
                || (request.getClaimedDepartment() != null && !request.getClaimedDepartment().isBlank())
                || roles.contains(RoleVocabulary.TEACHER);

        if (isTeacherApplication) {
            if (affiliationRequestRepository.existsByTeacher_UserIdAndStatus(user.getUserId(), AffiliationRequest.Status.PENDING)) {
                throw new ConflictException("You already have a pending affiliation request");
            }
            AffiliationRequest affiliationRequest = new AffiliationRequest();
            affiliationRequest.setTeacher(user);
            affiliationRequest.setClaimedCollege(college);
            affiliationRequest.setClaimedDepartment(request.getClaimedDepartment());
            affiliationRequest.setIdDocumentUrl(request.getIdDocumentUrl());
            affiliationRequest.setStatus(AffiliationRequest.Status.PENDING);
            affiliationRequestRepository.save(affiliationRequest);
        } else {
            user.setCollege(college);
            userAccountRepository.save(user);
        }
        return UserResponseDto.from(user, roles);
    }

    private List<String> rolesOf(UserAccount user) {
        return userRoleRepository.findByUser_UserId(user.getUserId())
                .stream().map(UserRole::getRole).map(Role::getName).toList();
    }

    @Override
    @Transactional
    public AuthResponse refreshToken(String token) {
        RefreshToken nextRefreshToken = refreshTokenService.rotateRefreshToken(token);
        UserAccount user = nextRefreshToken.getUser();
        user.setLastActiveAt(LocalDateTime.now());
        userAccountRepository.save(user);

        List<String> roles = rolesOf(user);
        Long deptId = user.getDepartment() != null ? user.getDepartment().getDepartmentId() : null;
        String newAccessToken = jwtService.generateToken(user.getEmail(), user.getUserId(), roles, deptId);
        return new AuthResponse(newAccessToken, nextRefreshToken.getToken(), UserResponseDto.from(user, roles));
    }
}

