package com.learnsphere.payments;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The payments service publishes its OpenAPI document (generated from the controllers) and the
 * suite writes it to {@code target/openapi.json}: orders need a bearer token; the Razorpay webhook
 * is public but signed (X-Razorpay-Signature).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class PaymentsOpenApiDocumentTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("learnsphere_payments").withUsername("test").withPassword("test");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void publishesTheContractAndWritesItForCi() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode doc = objectMapper.readTree(body);

        assertThat(doc.at("/info/title").asText()).isEqualTo("LearnSphere Payments API");
        assertThat(doc.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(doc.get("security").toString()).contains("bearerAuth");
        assertThat(doc.at("/paths/~1api~1payments~1orders/post/summary").asText()).isNotBlank();
        assertThat(doc.at("/paths/~1api~1payments~1orders~1verify/post/tags/0").asText()).isEqualTo("Orders");
        JsonNode webhook = doc.at("/paths/~1api~1payments~1webhook/post");
        assertThat(webhook.at("/tags/0").asText()).isEqualTo("Webhooks");
        assertThat(webhook.get("security")).isNotNull().isEmpty();
        // The published contract is the real service only: the test-profile simulation fake
        // (TestOrderSimulationController, src/test) must not leak into the snapshot.
        assertThat(doc.at("/paths/~1api~1payments~1orders~1simulate-success").isMissingNode())
                .as("test-only simulate-success is not part of the contract").isTrue();

        Path output = Path.of("target", "openapi.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, body);
        assertThat(output).isNotEmptyFile();
    }
}
