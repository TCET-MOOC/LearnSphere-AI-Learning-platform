package com.MOOC.OnlineLearningPlatfrom;

import com.MOOC.OnlineLearningPlatfrom.Entity.RefreshToken;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.RefreshTokenRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Service.UserAdminService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-06 (token-compromise runbook, `Docs/runbooks/token-compromise.md`): the two account-level
 * containment steps must actually end the attacker's session. A refresh cookie lives 7 days
 * (W1-05); without revocation it survives a password reset, and an account that is blacklisted and
 * later reactivated gets every old session back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SessionRevocationOnCompromiseTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private UserAdminService userAdminService;

    private String activeSession(UserAccount user) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setToken("stolen-" + UUID.randomUUID());
        token.setFamilyId(UUID.randomUUID().toString());
        token.setStatus(RefreshToken.Status.ACTIVE);
        token.setExpiresAt(LocalDateTime.now().plusDays(7));
        return refreshTokenRepository.save(token).getToken();
    }

    @Test
    void aPasswordResetEndsEverySessionOfThatAccount() throws Exception {
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        String stolen = activeSession(student);

        String forgot = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@learnsphere.com\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String resetToken = JsonPath.read(forgot, "$.resetToken");
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"newPassword\":\"N3w!Passw0rd\"}"))
                .andExpect(status().isOk());

        assertThat(refreshTokenRepository.findByToken(stolen).orElseThrow().getStatus()).isEqualTo(RefreshToken.Status.REVOKED);
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", stolen)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blacklistingRevokesSessionsSoReactivationDoesNotRestoreThem() throws Exception {
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        String stolen = activeSession(student);

        userAdminService.updateStatus(student.getUserId(), "BLACKLISTED");
        userAdminService.updateStatus(student.getUserId(), "ACTIVE");

        assertThat(refreshTokenRepository.findByToken(stolen).orElseThrow().getStatus()).isEqualTo(RefreshToken.Status.REVOKED);
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", stolen)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void flaggingAnAccountKeepsItsSessions() throws Exception {
        UserAccount student = userAccountRepository.findByEmail("student@learnsphere.com");
        String session = activeSession(student);

        userAdminService.updateStatus(student.getUserId(), "FLAGGED");

        assertThat(refreshTokenRepository.findByToken(session).orElseThrow().getStatus()).isEqualTo(RefreshToken.Status.ACTIVE);
    }
}
