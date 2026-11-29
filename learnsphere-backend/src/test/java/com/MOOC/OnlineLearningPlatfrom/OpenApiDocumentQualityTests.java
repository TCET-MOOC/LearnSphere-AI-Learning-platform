package com.MOOC.OnlineLearningPlatfrom;

import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The published OpenAPI document is a usable reference: every operation has a summary and sits in
 * a named functional group (not a Java class name); the security shown matches SecurityConfig —
 * bearer token by default, none on public endpoints, the internal key on /internal/**.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocumentQualityTests extends PostgresIntegrationTest {

    private static final Set<String> GROUPS = Set.of(
            "Auth & session", "Users & roles", "Colleges & departments", "Courses & catalogue", "Curriculum & media",
            "Enrolment & progress", "Assessments", "Teaching", "Community", "Moderation", "Commerce & reports",
            "AI", "Internal");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private JsonNode doc;

    @BeforeEach
    void load() throws Exception {
        doc = objectMapper.readTree(mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private record Op(String path, String method, JsonNode node) {}

    private List<Op> operations() {
        List<Op> ops = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> paths = doc.get("paths").fields();
        while (paths.hasNext()) {
            Map.Entry<String, JsonNode> p = paths.next();
            Iterator<Map.Entry<String, JsonNode>> methods = p.getValue().fields();
            while (methods.hasNext()) {
                Map.Entry<String, JsonNode> m = methods.next();
                ops.add(new Op(p.getKey(), m.getKey(), m.getValue()));
            }
        }
        return ops;
    }

    private Op op(String method, String path) {
        return operations().stream().filter(o -> o.path.equals(path) && o.method.equals(method)).findFirst()
                .orElseThrow(() -> new AssertionError(method + " " + path + " not in the document"));
    }

    @Test
    void everyOperationHasASummaryAndANamedGroup() {
        List<String> missingSummary = new ArrayList<>();
        Set<String> tagsUsed = new HashSet<>();
        for (Op o : operations()) {
            if (!o.node.hasNonNull("summary") || o.node.get("summary").asText().isBlank()) missingSummary.add(o.method + " " + o.path);
            o.node.withArray("tags").forEach(t -> tagsUsed.add(t.asText()));
        }
        assertThat(missingSummary).isEmpty();
        assertThat(tagsUsed).isSubsetOf(GROUPS);

        Set<String> described = new HashSet<>();
        doc.withArray("tags").forEach(t -> {
            if (t.hasNonNull("description")) described.add(t.get("name").asText());
        });
        assertThat(described).containsAll(tagsUsed);
    }

    @Test
    void securityShownMatchesSecurityConfig() {
        assertThat(doc.get("security").toString()).contains("bearerAuth");
        assertThat(doc.at("/components/securitySchemes/internalKey/name").asText()).isEqualTo("X-Internal-Key");

        for (String[] publicOp : new String[][]{
                {"post", "/api/auth/login"}, {"get", "/api/courses"}, {"get", "/api/courses/{id}"},
                {"get", "/api/courses/{id}/outline"}, {"get", "/api/instructors/{id}"},
                {"get", "/api/certificates/verify/{code}"}, {"get", "/api/contents/{id}/playback"}}) {
            assertThat(op(publicOp[0], publicOp[1]).node.get("security"))
                    .as(publicOp[0] + " " + publicOp[1] + " is public").isNotNull().isEmpty();
        }
        assertThat(op("post", "/internal/enroll").node.get("security").toString()).contains("internalKey");
        assertThat(op("get", "/api/users/me").node.has("security")).as("protected ops inherit bearerAuth").isFalse();
        assertThat(op("get", "/api/admin/reports/summary").node.has("security")).isFalse();
    }
}
