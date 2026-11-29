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
import java.util.regex.Pattern;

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
}
