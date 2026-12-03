package com.MOOC.OnlineLearningPlatfrom;

import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.PasswordResetTokenRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-06 security finding (2026-12-03, user decision "demo/test only"): `POST /api/auth/forgot-password`
 * returned the reset token in its response in every profile, so anyone who knew an e-mail address
 * could reset that password (account takeover). Outside demo/test the response must be the generic
 * message only; the token is still created for a future e-mail delivery.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=test-only-jwt-secret-for-the-prod-profile-0123456789-abcdefghijklmnopqrstuvwxyz",
        "app.jwt.expiration-ms=900000",
        "internal.api.key=test-only-internal-key",
        "app.cors.allowed-origins=http://localhost:4200",
        "app.upload.dir=target/test-uploads",
        "app.ai.nvidia.api-key=test-key-not-used",
        "app.ai.nvidia.base-url=https://integrate.api.nvidia.com/v1",
        "app.ai.nvidia.model=meta/llama-3.1-70b-instruct",
        "logging.level.org.hibernate.SQL=warn"
})
@ActiveProfiles("prod")
@AutoConfigureMockMvc
@Testcontainers
class ProdPasswordResetTokenTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("MOOC")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;

    @Test
    void forgotPasswordNeverHandsTheResetTokenToTheCallerInProduction() throws Exception {
        UserAccount victim = new UserAccount();
        victim.setEmail("victim@college.test");
        victim.setFullName("Victim");
        victim.setPassword("{noop}x");
        victim.setStatus(UserAccount.Status.ACTIVE);
        userAccountRepository.save(victim);

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"victim@college.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sent"))))
                .andExpect(jsonPath("$.resetToken").doesNotExist());

        assertThat(passwordResetTokenRepository.count()).as("the token is still issued for e-mail delivery").isEqualTo(1);
    }

    @Test
    void anUnknownAddressGetsTheSameAnswer() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@college.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.resetToken").doesNotExist());
    }
}
