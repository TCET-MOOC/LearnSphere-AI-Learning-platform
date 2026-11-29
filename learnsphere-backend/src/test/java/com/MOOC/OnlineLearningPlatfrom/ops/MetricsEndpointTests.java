package com.MOOC.OnlineLearningPlatfrom.ops;

import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-08 (spec §7; G-F14): Prometheus metrics (request latency histogram, errors, JVM, pool) are
 * served at {@code /actuator/prometheus} only with the configured scrape token; other actuator
 * endpoints stay unexposed.
 */
@SpringBootTest(properties = "app.metrics.token=test-metrics-token")
@AutoConfigureMockMvc
@AutoConfigureObservability
@ActiveProfiles("test")
class MetricsEndpointTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void prometheusNeedsTheScrapeTokenAndCarriesLatencyHistograms() throws Exception {
        mockMvc.perform(get("/api/courses")).andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer test-metrics-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("http_server_requests_seconds_bucket")))
                .andExpect(content().string(containsString("application=\"learnsphere-backend\"")))
                .andExpect(content().string(containsString("hikaricp_connections_active")));
    }

    @Test
    void otherActuatorEndpointsAreNotExposed() throws Exception {
        // Not exposed: rejected before routing (401) or not found; never served.
        mockMvc.perform(get("/actuator/env").header(HttpHeaders.AUTHORIZATION, "Bearer test-metrics-token"))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
