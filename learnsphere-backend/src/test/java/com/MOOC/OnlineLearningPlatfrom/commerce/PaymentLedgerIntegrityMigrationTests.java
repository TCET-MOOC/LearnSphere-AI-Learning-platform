package com.MOOC.OnlineLearningPlatfrom.commerce;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * H-05 ships M-07 (`PLAN.md` §8; A-21): ledger integrity on the existing `payments` table.
 * The migration first resolves exact duplicate rows of one gateway payment id, stops with a report
 * when rows cannot be resolved safely (conflicting duplicates, missing user/course/amount, amount ≤ 0),
 * then adds UNIQUE `gateway_payment_id`, NOT NULL `user_id`/`course_id`/`amount`, CHECK `amount > 0`,
 * index `(status, paid_at)` and normalises the status vocabulary (PENDING→CREATED, SUCCESS→PAID).
 */
@Testcontainers
class PaymentLedgerIntegrityMigrationTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("MOOC").withUsername("test").withPassword("test");

    @BeforeEach
    void emptyDatabase() throws SQLException {
        exec("DROP SCHEMA public CASCADE", "CREATE SCHEMA public");
    }

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private void exec(String... sql) throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            for (String q : sql) s.execute(q);
        }
    }

    private long count(String sql) throws SQLException {
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    /** Version 30 schema with one teacher, two students and one paid course. */
    private void legacyLedger(String... paymentRows) throws SQLException {
        flyway("30").migrate();
        exec("INSERT INTO users (user_id, email, full_name, password) VALUES "
                        + "(901, 't@x.test', 'T', 'h'), (902, 's1@x.test', 'S1', 'h'), (903, 's2@x.test', 'S2', 'h')",
                "INSERT INTO courses (id, title, status, price, teacher_id) VALUES (801, 'Paid', 'LIVE', 1000, 901)");
        for (String row : paymentRows) {
            exec("INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at, paid_at) VALUES " + row);
        }
    }

    @Test
    void exactDuplicatesCollapseToOneRowAndStatusesAreNormalised() throws Exception {
        legacyLedger(
                "(902, 801, 1000, 'INR', 'SUCCESS', 'order_a', 'pay_a', TIMESTAMP '2026-11-01 10:00', TIMESTAMP '2026-11-01 10:01')",
                "(902, 801, 1000, 'INR', 'SUCCESS', 'order_a', 'pay_a', TIMESTAMP '2026-11-01 10:00', TIMESTAMP '2026-11-01 10:01')",
                "(903, 801, 1000, 'INR', 'PENDING', 'order_b', NULL, TIMESTAMP '2026-11-02 10:00', NULL)",
                "(903, 801, 1000, 'INR', 'FAILED', 'order_c', NULL, TIMESTAMP '2026-11-03 10:00', NULL)");
        long firstId = count("SELECT min(id) FROM payments WHERE gateway_payment_id = 'pay_a'");

        flyway("latest").migrate();

        assertThat(count("SELECT count(*) FROM payments WHERE gateway_payment_id = 'pay_a'")).isEqualTo(1);
        assertThat(count("SELECT id FROM payments WHERE gateway_payment_id = 'pay_a'")).as("the earliest row is kept").isEqualTo(firstId);
        assertThat(count("SELECT count(*) FROM payments WHERE status = 'PAID'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM payments WHERE status = 'CREATED'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM payments WHERE status = 'FAILED'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM payments WHERE status IN ('PENDING', 'SUCCESS')")).isZero();
        assertThat(count("SELECT count(*) FROM pg_indexes WHERE tablename = 'payments' AND indexdef LIKE '%(status, paid_at)%'")).isEqualTo(1);
    }

    @Test
    void theNewConstraintsRejectBadLedgerRows() throws Exception {
        legacyLedger("(902, 801, 1000, 'INR', 'SUCCESS', 'order_a', 'pay_a', now(), now())");
        flyway("latest").migrate();

        String insert = "INSERT INTO payments (user_id, course_id, amount, currency, status, gateway_order_id, gateway_payment_id, created_at) VALUES ";
        assertThatThrownBy(() -> exec(insert + "(903, 801, 1000, 'INR', 'PAID', 'order_x', 'pay_a', now())"))
                .as("second row for one gateway payment id").hasMessageContaining("payments_gateway_payment_id_key");
        assertThatThrownBy(() -> exec(insert + "(NULL, 801, 1000, 'INR', 'PAID', 'order_y', 'pay_y', now())")).hasMessageContaining("user_id");
        assertThatThrownBy(() -> exec(insert + "(903, NULL, 1000, 'INR', 'PAID', 'order_y', 'pay_y', now())")).hasMessageContaining("course_id");
        assertThatThrownBy(() -> exec(insert + "(903, 801, NULL, 'INR', 'PAID', 'order_y', 'pay_y', now())")).hasMessageContaining("amount");
        assertThatThrownBy(() -> exec(insert + "(903, 801, 0, 'INR', 'PAID', 'order_y', 'pay_y', now())")).hasMessageContaining("payments_amount_positive");
        assertThatThrownBy(() -> exec(insert + "(903, 801, 1000, 'INR', 'SUCCESS', 'order_y', 'pay_y', now())")).hasMessageContaining("payments_status_check");
        exec(insert + "(903, 801, 1000, 'INR', 'CREATED', 'order_z', NULL, now())",
                insert + "(903, 801, 1000, 'INR', 'FAILED', 'order_w', NULL, now())");
    }

    @Test
    void conflictingDuplicatesStopTheMigrationWithoutChangingData() throws Exception {
        legacyLedger(
                "(902, 801, 1000, 'INR', 'SUCCESS', 'order_a', 'pay_a', now(), now())",
                "(903, 801, 1000, 'INR', 'SUCCESS', 'order_b', 'pay_a', now(), now())");

        assertThatThrownBy(() -> flyway("latest").migrate()).isInstanceOf(FlywayException.class)
                .hasMessageContaining("M-07").hasMessageContaining("conflicting");
        assertThat(count("SELECT count(*) FROM payments")).as("nothing deleted").isEqualTo(2);
        assertThat(count("SELECT count(*) FROM payments WHERE status = 'SUCCESS'")).as("nothing rewritten").isEqualTo(2);
        assertThat(count("SELECT max(version::int) FROM flyway_schema_history WHERE success")).isEqualTo(30);
    }

    @Test
    void rowsMissingUserCourseOrAmountStopTheMigration() throws Exception {
        legacyLedger("(NULL, 801, 1000, 'INR', 'PENDING', 'order_a', NULL, now(), NULL)");

        assertThatThrownBy(() -> flyway("latest").migrate()).isInstanceOf(FlywayException.class)
                .hasMessageContaining("M-07").hasMessageContaining("missing");
        assertThat(count("SELECT count(*) FROM payments")).isEqualTo(1);
    }

    @Test
    void nonPositiveAmountsStopTheMigration() throws Exception {
        legacyLedger("(902, 801, 0, 'INR', 'SUCCESS', 'order_a', 'pay_a', now(), now())");

        assertThatThrownBy(() -> flyway("latest").migrate()).isInstanceOf(FlywayException.class)
                .hasMessageContaining("M-07").hasMessageContaining("amount");
    }
}
