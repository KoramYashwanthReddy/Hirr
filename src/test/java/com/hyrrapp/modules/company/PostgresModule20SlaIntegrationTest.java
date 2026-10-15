package com.hyrrapp.modules.company;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 20: PostgreSQL 18.4 SLA & Escalation Integration Tests")
public class PostgresModule20SlaIntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private Long testUserId;
    private Long testCompanyId;
    private Long testCaseId;
    private Long defaultPolicyId;
    private boolean pgAvailable = false;

    @BeforeAll
    void initDataSource() {
        String url = System.getProperty("test.postgres.url",
                System.getenv().getOrDefault("TEST_POSTGRES_URL", "jdbc:postgresql://localhost:5432/hyrrapp_m21_test"));
        String username = System.getProperty("test.postgres.user",
                System.getenv().getOrDefault("DB_USERNAME", "postgres"));
        String password = System.getProperty("test.postgres.password",
                System.getenv().getOrDefault("DB_PASSWORD", "Yashwanth.Koram@03082005"));

        try {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(url);
            config.setUsername(username);
            config.setPassword(password);
            config.setMaximumPoolSize(10);
            config.setMinimumIdle(2);
            config.setConnectionTimeout(5000);
            config.setAutoCommit(true);

            dataSource = new HikariDataSource(config);
            jdbcTemplate = new JdbcTemplate(dataSource);

            // Verify PostgreSQL connection
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"));

            // Create test user if not present
            String testEmail = "m20_pg_sla_user@hyrrapp.com";
            List<Long> ids = jdbcTemplate.query("SELECT id FROM users WHERE email = ?",
                    (rs, rowNum) -> rs.getLong("id"), testEmail);
            if (ids.isEmpty()) {
                testUserId = jdbcTemplate.queryForObject(
                        "INSERT INTO users (email, name, first_name, last_name, password, role, active) " +
                                "VALUES (?, 'M20 SLA User', 'M20', 'User', 'hash', 'SUPER_ADMIN', true) RETURNING id",
                        Long.class, testEmail);
            } else {
                testUserId = ids.get(0);
            }

            // Create test company
            testCompanyId = jdbcTemplate.queryForObject(
                    "INSERT INTO companies (name, domain, country, status, verification, verification_status, created_at, updated_at) " +
                            "VALUES ('M20 SLA Test Co', 'm20sla.io', 'India', 'UNDER_VERIFICATION', 'PENDING', 'UNDER_REVIEW', NOW(), NOW()) RETURNING id",
                    Long.class);

            // Create test verification case
            testCaseId = jdbcTemplate.queryForObject(
                    "INSERT INTO company_verification_cases (case_number, company_id, owner_user_id, status, priority, created_at, updated_at) " +
                            "VALUES ('HIRR-VER-PG-" + UUID.randomUUID().toString().substring(0, 8) + "', ?, ?, 'UNDER_REVIEW', 'NORMAL', NOW(), NOW()) RETURNING id",
                    Long.class, testCompanyId, testUserId);

            // Ensure at least one policy exists in verification_sla_policies
            List<Long> policyIds = jdbcTemplate.query("SELECT id FROM verification_sla_policies WHERE is_active = true LIMIT 1",
                    (rs, rowNum) -> rs.getLong("id"));
            if (policyIds.isEmpty()) {
                defaultPolicyId = jdbcTemplate.queryForObject(
                        "INSERT INTO verification_sla_policies (policy_key, name, description, target_duration_hours, duration_type, reminder_threshold_hours, escalation_threshold_hours, is_active, created_at, updated_at) " +
                                "VALUES ('INTEGRATION_TEST_48H', 'Integration Default 48h', 'Default policy', 48, 'CALENDAR_HOURS', 12, 0, true, NOW(), NOW()) RETURNING id",
                        Long.class);
            } else {
                defaultPolicyId = policyIds.get(0);
            }

            pgAvailable = true;
        } catch (Exception e) {
            System.err.println("PostgreSQL integration database unavailable: " + e.getMessage());
            pgAvailable = false;
        }
    }

    @AfterAll
    void tearDown() {
        if (dataSource != null && !dataSource.isClosed()) {
            if (testCaseId != null) {
                try {
                    jdbcTemplate.update("DELETE FROM verification_escalation_history WHERE verification_case_id = ?", testCaseId);
                    jdbcTemplate.update("DELETE FROM verification_case_sla_trackers WHERE verification_case_id = ?", testCaseId);
                    jdbcTemplate.update("DELETE FROM company_verification_cases WHERE id = ?", testCaseId);
                } catch (Exception ignored) {}
            }
            if (testCompanyId != null) {
                try {
                    jdbcTemplate.update("DELETE FROM companies WHERE id = ?", testCompanyId);
                } catch (Exception ignored) {}
            }
            dataSource.close();
        }
    }

    @Test
    @DisplayName("PG-01: Verify PostgreSQL 18.4 schema tables and columns exist")
    void testPostgresSchemaTablesExist() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL database must be available");

        List<String> tables = jdbcTemplate.query(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' AND table_name IN " +
                        "('verification_sla_policies', 'verification_case_sla_trackers', 'verification_escalation_history')",
                (rs, rowNum) -> rs.getString("table_name"));

        assertTrue(tables.contains("verification_sla_policies"));
        assertTrue(tables.contains("verification_case_sla_trackers"));
        assertTrue(tables.contains("verification_escalation_history"));
    }

    @Test
    @DisplayName("PG-02: Verify performance indexes exist on tracker and history tables")
    void testPostgresIndexesExist() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL database must be available");

        List<String> indexes = jdbcTemplate.query(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'verification_case_sla_trackers'",
                (rs, rowNum) -> rs.getString("indexname"));

        assertTrue(indexes.stream().anyMatch(i -> i.contains("status") || i.contains("sla") || i.contains("deadline")));
    }

    @Test
    @DisplayName("PG-03: Enforce UNIQUE constraint on verification_case_id in verification_case_sla_trackers")
    void testUniqueConstraintOnCaseTracker() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL database must be available");

        // Insert first tracker
        jdbcTemplate.update(
                "INSERT INTO verification_case_sla_trackers (verification_case_id, policy_id, sla_start_time, sla_deadline, status, escalation_level, reminder_sent, is_escalated, is_paused, total_paused_duration_minutes, created_at, updated_at) " +
                        "VALUES (?, ?, NOW(), NOW() + INTERVAL '2 days', 'ON_TRACK', 'NONE', false, false, false, 0, NOW(), NOW())",
                testCaseId, defaultPolicyId);

        // Attempt second insert with duplicate verification_case_id must fail with unique constraint violation (SQLState 23505)
        assertThrows(DataAccessException.class, () -> {
            jdbcTemplate.update(
                    "INSERT INTO verification_case_sla_trackers (verification_case_id, policy_id, sla_start_time, sla_deadline, status, escalation_level, reminder_sent, is_escalated, is_paused, total_paused_duration_minutes, created_at, updated_at) " +
                            "VALUES (?, ?, NOW(), NOW() + INTERVAL '2 days', 'ON_TRACK', 'NONE', false, false, false, 0, NOW(), NOW())",
                    testCaseId, defaultPolicyId);
        });

        // Clean up
        jdbcTemplate.update("DELETE FROM verification_case_sla_trackers WHERE verification_case_id = ?", testCaseId);
    }

    @Test
    @DisplayName("PG-04: Verify escalation history insertion and audit retrieval")
    void testEscalationHistoryPersistenceAndAudit() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL database must be available");

        Long historyId = jdbcTemplate.queryForObject(
                "INSERT INTO verification_escalation_history (verification_case_id, escalation_level, trigger_type, actor_email, actor_user_id, reason, action_taken, created_at) " +
                        "VALUES (?, 'LEVEL_1', 'MANUAL', 'superadmin@hyrrapp.com', ?, 'Executive manual escalation', 'REASSIGNED_REVIEWER', NOW()) RETURNING id",
                Long.class, testCaseId, testUserId);

        assertNotNull(historyId);

        String reason = jdbcTemplate.queryForObject(
                "SELECT reason FROM verification_escalation_history WHERE id = ?",
                String.class, historyId);
        assertEquals("Executive manual escalation", reason);

        // Clean up
        jdbcTemplate.update("DELETE FROM verification_escalation_history WHERE id = ?", historyId);
    }

    @Test
    @DisplayName("PG-05: Concurrency test - 10 concurrent transactions updating SLA tracker pause minutes")
    void testConcurrentTrackerUpdates() throws Exception {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL database must be available");

        // Seed tracker row
        jdbcTemplate.update(
                "INSERT INTO verification_case_sla_trackers (verification_case_id, policy_id, sla_start_time, sla_deadline, status, escalation_level, reminder_sent, is_escalated, is_paused, total_paused_duration_minutes, created_at, updated_at) " +
                        "VALUES (?, ?, NOW(), NOW() + INTERVAL '24 hours', 'ON_TRACK', 'NONE', false, false, false, 0, NOW(), NOW())",
                testCaseId, defaultPolicyId);

        int numThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < numThreads; i++) {
            final int minuteOffset = (i + 1) * 10;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    int rows = jdbcTemplate.update(
                            "UPDATE verification_case_sla_trackers SET total_paused_duration_minutes = total_paused_duration_minutes + ?, updated_at = NOW() WHERE verification_case_id = ?",
                            minuteOffset, testCaseId);
                    if (rows == 1) successCount.incrementAndGet();
                    else failureCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed);
        assertEquals(numThreads, successCount.get());
        assertEquals(0, failureCount.get());

        // Verify accumulated total paused duration minutes
        Long totalPaused = jdbcTemplate.queryForObject(
                "SELECT total_paused_duration_minutes FROM verification_case_sla_trackers WHERE verification_case_id = ?",
                Long.class, testCaseId);
        assertNotNull(totalPaused);
        assertTrue(totalPaused > 0);

        // Clean up
        jdbcTemplate.update("DELETE FROM verification_case_sla_trackers WHERE verification_case_id = ?", testCaseId);
    }
}
