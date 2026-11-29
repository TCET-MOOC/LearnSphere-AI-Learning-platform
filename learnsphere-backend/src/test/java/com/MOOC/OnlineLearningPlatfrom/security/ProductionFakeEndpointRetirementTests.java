package com.MOOC.OnlineLearningPlatfrom.security;

import com.MOOC.OnlineLearningPlatfrom.Controller.YouTubePublishController;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubePublishService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-17: no fake or operator-only endpoint is reachable by ordinary users in production.
 * <ul>
 *   <li>The YouTube publish simulators ({@code simulate-complete}/{@code simulate-error}) let any
 *       teacher mark a publish job done with an arbitrary video id; they now exist only as a
 *       {@code test}-profile fake under src/test (same pattern as W6-04's payments simulate-success).</li>
 *   <li>{@code POST /api/notifications/outbox/process} triggers delivery of every queued
 *       notification; only an admin may run it on demand (the scheduler runs it anyway).</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductionFakeEndpointRetirementTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;

    private RequestPostProcessor as(String email) {
        UserAccount account = userAccountRepository.findByEmail(email);
        return user(userDetailsService.loadUserByUsername(account.getEmail()));
    }

    @Test
    @DisplayName("Production YouTube publish controller and service declare no simulators")
    void productionCodeHasNoPublishSimulators() {
        List<String> simulators = new ArrayList<>();
        for (Class<?> type : List.of(YouTubePublishController.class, YouTubePublishService.class)) {
            Arrays.stream(type.getDeclaredMethods()).map(Method::getName)
                    .filter(name -> name.toLowerCase().contains("simulate"))
                    .forEach(name -> simulators.add(type.getSimpleName() + "." + name));
        }
        assertThat(simulators).as("simulators belong in a test-profile fake").isEmpty();
    }

    @Test
    @DisplayName("The published API document lists no simulate endpoints")
    void apiDocumentHasNoSimulateEndpoints() throws Exception {
        JsonNode doc = objectMapper.readTree(mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        List<String> simulatePaths = new ArrayList<>();
        doc.get("paths").fieldNames().forEachRemaining(path -> {
            if (path.contains("simulate")) simulatePaths.add(path);
        });
        assertThat(simulatePaths).isEmpty();
    }

    @Test
    @DisplayName("Students and teachers cannot trigger outbox delivery")
    void outboxProcessingIsForbiddenToNonAdmins() throws Exception {
        mockMvc.perform(post("/api/notifications/outbox/process").with(as("student@learnsphere.com")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/notifications/outbox/process").with(as("teacher@learnsphere.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An admin can trigger outbox delivery on demand")
    void adminCanProcessOutbox() throws Exception {
        mockMvc.perform(post("/api/notifications/outbox/process").with(as("admin@learnsphere.com")))
                .andExpect(status().isOk());
    }
}
