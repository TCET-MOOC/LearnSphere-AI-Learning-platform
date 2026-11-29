package com.MOOC.OnlineLearningPlatfrom.Config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.AntPathMatcher;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Makes the generated OpenAPI document a usable reference:
 * <ul>
 *   <li>every operation sits in a named functional group (instead of the Java class name) and has a
 *       summary (derived from the handler name unless the method declares one);</li>
 *   <li>the security shown matches {@link SecurityConfig}: a bearer token by default, none for the
 *       public endpoints, and the {@code X-Internal-Key} header for {@code /internal/**}.</li>
 * </ul>
 * The public-path table below mirrors SecurityConfig; {@code OpenApiDocumentQualityTests} pins
 * representative public and protected operations so the two cannot drift silently.
 */
@Configuration
public class OpenApiReferenceCustomizer {

    /** Group → description, in display order. */
    private static final Map<String, String> GROUPS = new LinkedHashMap<>();

    static {
        GROUPS.put("Auth & session", "Registration, login, refresh-cookie rotation, logout and password reset.");
        GROUPS.put("Users & roles", "The signed-in user's profile and settings; admin user, role and status management.");
        GROUPS.put("Colleges & departments", "Colleges, verification, teacher affiliations, departments and college entitlements.");
        GROUPS.put("Courses & catalogue", "Course CRUD and publication, the public catalogue, course page, outline, trending and instructor profiles.");
        GROUPS.put("Curriculum & media", "Modules, content items, uploads and files, playback descriptors, transcripts and YouTube import/publish.");
        GROUPS.put("Enrolment & progress", "Enrolments, watch progress, My Courses, notes, bookmarks, certificates and leaderboards.");
        GROUPS.put("Assessments", "Tests and questions, attempts and answers, grading and assignments.");
        GROUPS.put("Teaching", "Teacher views of students and standings.");
        GROUPS.put("Community", "Discussions, announcements, messages, notifications, reviews and live sessions.");
        GROUPS.put("Moderation", "Flagged content, censoring and sentiment.");
        GROUPS.put("Commerce & reports", "Payments ledger, royalties, revenue, payouts and admin reports/exports.");
        GROUPS.put("AI", "AI quiz generation, transcript summaries and the study assistant.");
        GROUPS.put("Internal", "Service-to-service endpoints (payments → backend); X-Internal-Key + X-Service-Id, never public.");
    }

    /** Controller simple name → group. */
    private static final Map<String, String> CONTROLLERS = Map.ofEntries(
            Map.entry("AuthController", "Auth & session"),
            Map.entry("UserAccountController", "Users & roles"),
            Map.entry("UserAdminController", "Users & roles"),
            Map.entry("UserRoleController", "Users & roles"),
            Map.entry("RoleController", "Users & roles"),
            Map.entry("AdminController", "Colleges & departments"),
            Map.entry("CollegeController", "Colleges & departments"),
            Map.entry("CollegeEntitlementController", "Colleges & departments"),
            Map.entry("DepartmentController", "Colleges & departments"),
            Map.entry("CourseController", "Courses & catalogue"),
            Map.entry("CourseAdminController", "Courses & catalogue"),
            Map.entry("CourseOutlineController", "Courses & catalogue"),
            Map.entry("TrendingController", "Courses & catalogue"),
            Map.entry("InstructorProfileController", "Courses & catalogue"),
            Map.entry("ModuleController", "Curriculum & media"),
            Map.entry("ContentController", "Curriculum & media"),
            Map.entry("ContentTranscriptController", "Curriculum & media"),
            Map.entry("UploadController", "Curriculum & media"),
            Map.entry("FileController", "Curriculum & media"),
            Map.entry("YouTubeController", "Curriculum & media"),
            Map.entry("YouTubePublishController", "Curriculum & media"),
            Map.entry("EnrollmentController", "Enrolment & progress"),
            Map.entry("StudentController", "Enrolment & progress"),
            Map.entry("CertificateController", "Enrolment & progress"),
            Map.entry("LeaderboardController", "Enrolment & progress"),
            Map.entry("NoteController", "Enrolment & progress"),
            Map.entry("BookmarkController", "Enrolment & progress"),
            Map.entry("AssessmentController", "Assessments"),
            Map.entry("TestController", "Assessments"),
            Map.entry("TeacherAssessmentController", "Assessments"),
            Map.entry("TeacherGradingController", "Assessments"),
            Map.entry("AssignmentController", "Assessments"),
            Map.entry("TeacherStudentsController", "Teaching"),
            Map.entry("DiscussionThreadController", "Community"),
            Map.entry("AnnouncementController", "Community"),
            Map.entry("MessagingController", "Community"),
            Map.entry("NotificationController", "Community"),
            Map.entry("FeedbackController", "Community"),
            Map.entry("LiveSessionController", "Community"),
            Map.entry("LiveChatWebSocketController", "Community"),
            Map.entry("ModerationController", "Moderation"),
            Map.entry("CensorController", "Moderation"),
            Map.entry("SentimentController", "Moderation"),
            Map.entry("PaymentController", "Commerce & reports"),
            Map.entry("RoyaltyController", "Commerce & reports"),
            Map.entry("RevenueController", "Commerce & reports"),
            Map.entry("PayoutAdminController", "Commerce & reports"),
            Map.entry("LedgerAdminController", "Commerce & reports"),
            Map.entry("ReportsController", "Commerce & reports"),
            Map.entry("AiController", "AI"),
            Map.entry("ChatbotController", "AI"),
            Map.entry("InternalController", "Internal"));

    /** One public rule from SecurityConfig: HTTP method ("*" = any) and path pattern. */
    private record Rule(String method, String pattern) {}

    /** Authenticated even though a broader public rule would match (checked first, as in SecurityConfig). */
    private static final List<Rule> AUTHENTICATED_FIRST = List.of(
            new Rule("post", "/api/ai/extract-questions"),
            new Rule("post", "/api/ai/summarize-transcript"),
            new Rule("*", "/api/courses/*/threads"),
            new Rule("*", "/api/courses/*/announcements"));

    private static final List<Rule> PUBLIC = List.of(
            new Rule("*", "/api/auth/register"), new Rule("*", "/api/auth/login"),
            new Rule("*", "/api/auth/forgot-password"), new Rule("*", "/api/auth/reset-password"),
            new Rule("*", "/api/auth/refresh"), new Rule("*", "/api/auth/logout"),
            new Rule("*", "/api/ai/**"),
            new Rule("get", "/api/colleges"),
            new Rule("get", "/api/departments"), new Rule("get", "/api/departments/**"),
            new Rule("get", "/api/courses"), new Rule("get", "/api/courses/**"),
            new Rule("get", "/api/instructors/*"),
            new Rule("get", "/api/certificates/verify/**"),
            new Rule("get", "/api/contents/*/stream"),
            new Rule("get", "/api/contents/*/playback"));

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    @Bean
    public OperationCustomizer groupAndSummarise() {
        return (operation, handlerMethod) -> {
            String controller = handlerMethod.getBeanType().getSimpleName();
            operation.setTags(List.of(CONTROLLERS.getOrDefault(controller, "Internal")));
            if (operation.getSummary() == null || operation.getSummary().isBlank()) {
                operation.setSummary(humanise(handlerMethod.getMethod().getName()));
            }
            return operation;
        };
    }

    @Bean
    public OpenApiCustomizer groupsAndSecurity() {
        return openApi -> {
            List<Tag> tags = new ArrayList<>();
            GROUPS.forEach((name, description) -> tags.add(new Tag().name(name).description(description)));
            openApi.setTags(tags);

            openApi.getComponents().addSecuritySchemes("internalKey", new SecurityScheme()
                    .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-Internal-Key")
                    .description("Shared service key; requests must also send X-Service-Id: payments-service."));
            openApi.setSecurity(List.of(new SecurityRequirement().addList("bearerAuth")));

            if (openApi.getPaths() == null) return;
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, op) ->
                    applySecurity(path, method, op)));
        };
    }

    private static void applySecurity(String path, PathItem.HttpMethod method, Operation op) {
        String m = method.name().toLowerCase();
        String antPath = path.replaceAll("\\{[^/]+}", "x");
        if (antPath.startsWith("/internal/")) {
            op.setSecurity(List.of(new SecurityRequirement().addList("internalKey")));
        } else if (!matches(AUTHENTICATED_FIRST, m, antPath) && matches(PUBLIC, m, antPath)) {
            op.setSecurity(new ArrayList<>()); // explicit empty list = no authentication
        }
    }

    private static boolean matches(List<Rule> rules, String method, String path) {
        return rules.stream().anyMatch(r -> (r.method().equals("*") || r.method().equals(method))
                && MATCHER.match(r.pattern(), path));
    }

    /** "getCourseOutline" → "Get course outline". */
    static String humanise(String methodName) {
        String words = methodName.replaceAll("([a-z0-9])([A-Z])", "$1 $2").replaceAll("([A-Z]+)([A-Z][a-z])", "$1 $2");
        String lower = words.toLowerCase();
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
