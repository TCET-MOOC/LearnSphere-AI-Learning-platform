package com.MOOC.OnlineLearningPlatfrom.security;

import org.apache.catalina.util.ServerInfo;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootVersion;
import org.springframework.core.SpringVersion;
import org.springframework.security.core.SpringSecurityCoreVersion;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * W8-18 (W8-09 security scan, 2026-11-30): Spring Boot 3.3.5 shipped Tomcat 10.1.31, Spring Framework
 * 6.1.14 and Spring Security 6.3.4 with open critical advisories (CVSS 9.1–9.8). The services run on the
 * patched 3.5 line; this guard fails if the runtime slides back below it.
 */
class PatchedRuntimeVersionsTests {

    private static int[] parts(String version) {
        return Arrays.stream(version.split("[.-]")).limit(3).mapToInt(p -> p.matches("\\d+") ? Integer.parseInt(p) : 0).toArray();
    }

    private static boolean atLeast(String actual, String minimum) {
        return Arrays.compare(parts(actual), parts(minimum)) >= 0;
    }

    @Test
    void springBootIsOnThePatched35Line() {
        assertThat(SpringBootVersion.getVersion()).satisfies(v -> assertThat(atLeast(v, "3.5.16")).as("Spring Boot %s", v).isTrue());
    }

    @Test
    void frameworkSecurityAndTomcatAreThePatchedGenerations() {
        assertThat(atLeast(SpringVersion.getVersion(), "6.2.0")).as("Spring Framework %s", SpringVersion.getVersion()).isTrue();
        assertThat(atLeast(SpringSecurityCoreVersion.getVersion(), "6.5.0")).as("Spring Security %s", SpringSecurityCoreVersion.getVersion()).isTrue();
        assertThat(ServerInfo.getServerNumber()).as("Tomcat").isNotEqualTo("10.1.31.0");
        assertThat(atLeast(ServerInfo.getServerNumber(), "10.1.40")).as("Tomcat %s", ServerInfo.getServerNumber()).isTrue();
    }
}
