package com.learnsphere.payments;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * W8-17: no secret has a fallback value in any shipped profile ("no default secrets"). A fallback
 * JWT secret let the service accept tokens signed with a string that is public in the repository
 * whenever JWT_SECRET was not set (Compose did not pass it), so anyone could forge a userId.
 * Every secret must be a bare {@code ${VAR}} so a missing value fails at startup.
 */
class NoDefaultSecretsTests {

    private static final List<String> SECRET_KEYS = List.of(
            "app.jwt.secret", "razorpay.key.id", "razorpay.key.secret", "razorpay.webhook.secret",
            "internal.api.key");

    /** {@code ${NAME}} with no {@code :default}. */
    private static final Pattern BARE_PLACEHOLDER = Pattern.compile("\\$\\{[A-Z0-9_]+}");

    @Test
    void secretsHaveNoFallbackInAnyShippedProfile() throws IOException {
        List<String> violations = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(Path.of("src", "main", "resources"), "application*.properties")) {
            for (Path file : files) {
                Properties properties = new Properties();
                try (InputStream in = Files.newInputStream(file)) {
                    properties.load(in);
                }
                for (String key : SECRET_KEYS) {
                    String value = properties.getProperty(key);
                    if (value != null && !BARE_PLACEHOLDER.matcher(value.trim()).matches()) {
                        violations.add(file.getFileName() + ": " + key + " has a fallback or literal value");
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    /** H-02: optional integrations whose empty value means "switched off". */
    private static final Set<String> OPTIONAL_EMPTY_ALLOWED = Set.of("app.metrics.token");
    private static final Pattern VALUE_WITH_DEFAULT = Pattern.compile("@Value\\(\"\\$\\{([^:}]+):(.*?)}\"\\)");
    private static final Pattern SECRET_LIKE = Pattern.compile("(?i).*(secret|password|api[.-]?key|token).*");

    /** H-02: no {@code @Value} on a secret-like key carries a default (not even empty), except optional features. */
    @Test
    void noValueInjectionGivesASecretADefault() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path source : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = VALUE_WITH_DEFAULT.matcher(Files.readString(source));
                while (m.find()) {
                    String key = m.group(1);
                    if (!SECRET_LIKE.matcher(key).matches()) {
                        continue;
                    }
                    if (OPTIONAL_EMPTY_ALLOWED.contains(key) && m.group(2).isEmpty()) {
                        continue;
                    }
                    violations.add(source.getFileName() + ": " + m.group());
                }
            }
        }
        assertThat(violations).isEmpty();
    }
}
