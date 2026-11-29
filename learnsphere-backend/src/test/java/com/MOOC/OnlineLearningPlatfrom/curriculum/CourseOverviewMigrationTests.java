package com.MOOC.OnlineLearningPlatfrom.curriculum;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * W8-10 (M-16; A-29): the overview migration is additive. A LIVE course that existed before it
 * keeps working: `language` defaults to `en`, the three lists to `[]`, `updated_at` is backfilled
 * from `created_at`, and `users.headline` exists and is empty.
 */
@Testcontainers
class CourseOverviewMigrationTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("MOOC").withUsername("test").withPassword("test");

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    @Test
    void existingLiveCourseSurvivesTheOverviewMigration() throws Exception {
        flyway("29").migrate();
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO courses (title, status, created_at, price) "
                    + "VALUES ('Pre-existing live course', 'LIVE', TIMESTAMP '2026-01-15 10:00:00', 0)");
        }

        flyway("latest").migrate();

        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT status, language, learning_outcomes::text, requirements::text, "
                     + "target_audience::text, subtitle, level, preview_content_id, updated_at, created_at "
                     + "FROM courses WHERE title = 'Pre-existing live course'")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString("status")).isEqualTo("LIVE");
            assertThat(rs.getString("language")).isEqualTo("en");
            assertThat(rs.getString(3)).isEqualTo("[]");
            assertThat(rs.getString(4)).isEqualTo("[]");
            assertThat(rs.getString(5)).isEqualTo("[]");
            assertThat(rs.getString("subtitle")).isNull();
            assertThat(rs.getString("level")).isNull();
            assertThat(rs.getObject("preview_content_id")).isNull();
            assertThat(rs.getTimestamp("updated_at")).isEqualTo(rs.getTimestamp("created_at"));
        }
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT character_maximum_length FROM information_schema.columns "
                     + "WHERE table_name = 'users' AND column_name = 'headline'")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getInt(1)).isEqualTo(120);
        }
    }

    @Test
    void levelOutsideTheEnumIsRejectedByTheDatabase() throws Exception {
        flyway("latest").migrate();
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement s = c.createStatement()) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> s.executeUpdate(
                    "INSERT INTO courses (title, status, level) VALUES ('Bad level', 'DRAFT', 'EXPERT')"))
                    .hasMessageContaining("check");
        }
    }
}
