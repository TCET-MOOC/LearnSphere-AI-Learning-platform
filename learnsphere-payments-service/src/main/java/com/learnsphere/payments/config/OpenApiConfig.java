package com.learnsphere.payments.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * OpenAPI document for the payments service at {@code /v3/api-docs} (Swagger UI at
 * {@code /swagger-ui.html}); disabled in the prod profile like the backend's. Orders need the
 * user's bearer access token; the Razorpay webhook is public but HMAC-signed.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("LearnSphere Payments API")
                        .version("0.8.0")
                        .description("""
                                Razorpay checkout for LearnSphere courses. The server sets the price; the client
                                never does. A verified payment enrols the learner through the backend's
                                POST /internal/enroll (idempotent per gateway payment id). Failures are counted
                                in learnsphere_payment_failures_total{stage} (Docs/runbooks/failed-payment.md)."""))
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("The learner's access token from the main backend.")))
                .security(List.of(new SecurityRequirement().addList("bearerAuth")))
                .tags(List.of(
                        new Tag().name("Orders").description("Create an order at the server price, verify the checkout signature, list your orders."),
                        new Tag().name("Webhooks").description("Razorpay events (payment.captured / payment.failed); verified with X-Razorpay-Signature, no user token.")));
    }

    /** The service's real controllers → group. Anything else (e.g. a test-profile fake) is left out. */
    private static final Map<String, String> CONTROLLERS = Map.of(
            "OrderController", "Orders",
            "WebhookController", "Webhooks");

    private static final String EXCLUDE = "x-learnsphere-exclude";

    @Bean
    public OperationCustomizer paymentsGroupsAndSummaries() {
        return (operation, handlerMethod) -> {
            String group = CONTROLLERS.get(handlerMethod.getBeanType().getSimpleName());
            if (group == null) {
                operation.addExtension(EXCLUDE, true);
                return operation;
            }
            boolean webhook = group.equals("Webhooks");
            operation.setTags(List.of(group));
            if (operation.getSummary() == null || operation.getSummary().isBlank()) {
                String name = handlerMethod.getMethod().getName().replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase();
                operation.setSummary(Character.toUpperCase(name.charAt(0)) + name.substring(1));
            }
            if (webhook) {
                operation.setSecurity(new ArrayList<>());
            }
            return operation;
        };
    }

    /** Drops operations from non-contract controllers and keeps paths sorted for stable diffs. */
    @Bean
    public OpenApiCustomizer paymentsStableOrder() {
        return openApi -> {
            if (openApi.getPaths() == null) return;
            Paths sorted = new Paths();
            openApi.getPaths().keySet().stream().sorted().forEach(path -> {
                PathItem item = openApi.getPaths().get(path);
                for (PathItem.HttpMethod method : PathItem.HttpMethod.values()) {
                    Operation op = item.readOperationsMap().get(method);
                    if (op != null && op.getExtensions() != null && op.getExtensions().containsKey(EXCLUDE)) {
                        item.operation(method, null);
                    }
                }
                if (!item.readOperations().isEmpty()) sorted.addPathItem(path, item);
            });
            openApi.setPaths(sorted);
        };
    }
}
