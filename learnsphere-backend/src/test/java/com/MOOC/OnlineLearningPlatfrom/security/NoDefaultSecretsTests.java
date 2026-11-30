package com.MOOC.OnlineLearningPlatfrom.security;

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
 * H-02 (extends W8-17 to the backend and to Java code): no secret has a fallback value. Every secret
 * property is a bare {@code ${VAR}}, and no {@code @Value} on a secret-like key carries a default, so
 * a missing secret fails at startup instead of signing with a literal from the repository.
 * Only optional features whose empty value means "switched off" may default to empty.
 */
class NoDefaultSecretsTests {

    private static final List<String> SECRET_PROPERTIES = List.of(
            "app.jwt.secret", "internal.api.key", "app.seed.password");

    /** Optional integrations: an empty value disables the feature (metrics closed, AI unavailable). */
    private static final Set<String> OPTIONAL_EMPTY_ALLOWED = Set.of("app.metrics.token", "app.ai.nvidia.api-key");

    private static final Pattern BARE_PLACEHOLDER = Pattern.compile("\\$\\{[A-Z0-9_]+}");
    private static final Pattern VALUE_WITH_DEFAULT = Pattern.compile("@Value\\(\"\\$\\{([^:}]+):(.*?)}\"\\)");
    private static final Pattern SECRET_LIKE = Pattern.compile("(?i).*(secret|password|api[.-]?key|token).*");
    /** An empty default, possibly through one nested placeholder: {@code ""} or {@code ${NAME:}}. */
    private static final Pattern EMPTY_DEFAULT = Pattern.compile("|\\$\\{[A-Z0-9_]+:}");

    @Test
    void secretPropertiesHaveNoFallbackInAnyShippedProfile() throws IOException {
        List<String> violations = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(Path.of("src", "main", "resources"), "application*.properties")) {
            for (Path file : files) {
                Properties properties = new Properties();
                try (InputStream in = Files.newInputStream(file)) {
                    properties.load(in);
                }
                for (String key : SECRET_PROPERTIES) {
                    String value = properties.getProperty(key);
                    if (value != null && !BARE_PLACEHOLDER.matcher(value.trim()).matches()) {
                        violations.add(file.getFileName() + ": " + key + " has a fallback or literal value");
                    }
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void noValueInjectionGivesASecretADefault() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path source : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = VALUE_WITH_DEFAULT.matcher(Files.readString(source));
                while (m.find()) {
                    String key = m.group(1);
                    String fallback = m.group(2);
                    if (!SECRET_LIKE.matcher(key).matches()) {
                        continue;
                    }
                    if (OPTIONAL_EMPTY_ALLOWED.contains(key) && EMPTY_DEFAULT.matcher(fallback).matches()) {
                        continue;
                    }
                    violations.add(source.getFileName() + ": " + m.group());
                }
            }
        }
        assertThat(violations).isEmpty();
    }
}
