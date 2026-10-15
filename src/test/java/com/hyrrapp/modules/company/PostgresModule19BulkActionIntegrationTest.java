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
public class PostgresModule19BulkActionIntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private Long testUserId;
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

            // Verify connection and database version
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"));

            // Create test user if not present
            String testEmail = "m19_pg_bulk_test_user@hyrrapp.com";
            List<Long> ids = jdbcTemplate.query("SELECT id FROM users WHERE email = ?",
                    (rs, rowNum) -> rs.getLong("id"), testEmail);
            if (ids.isEmpty()) {
                testUserId = jdbcTemplate.queryForObject(
                        "INSERT INTO users (email, name, first_name, last_name, password, role, active) " +
                                "VALUES (?, 'M19 Bulk User', 'M19', 'User', 'hash', 'SUPER_ADMIN', true) RETURNING id",
                        Long.class, testEmail);
            } else {
                testUserId = ids.get(0);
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
            dataSource.close();
        }
    }

    @BeforeEach
    void checkPg() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL test instance must be available");
    }

    @Test
    @DisplayName("Verify PostgreSQL 18.4 schema for Module 19 tables and indexes")
    void testModule19SchemaAndIndexes() {
        // Check verification_bulk_operations table exists
        Integer opTableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'verification_bulk_operations'",
                Integer.class);
        assertEquals(1, opTableCount, "verification_bulk_operations table must exist in PostgreSQL");

        // Check verification_bulk_item_results table exists
        Integer itemTableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'verification_bulk_item_results'",
                Integer.class);
        assertEquals(1, itemTableCount, "verification_bulk_item_results table must exist in PostgreSQL");

        // Check idempotency unique index
        Integer idempIndexCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM pg_indexes WHERE tablename = 'verification_bulk_operations' AND indexname = 'idx_verif_bulk_op_user_idemp_unique'",
                Integer.class);
        assertEquals(1, idempIndexCount, "idx_verif_bulk_op_user_idemp_unique index must exist in PostgreSQL");

        // Check foreign key from item results to operations
        Integer fkCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.table_constraints WHERE table_name = 'verification_bulk_item_results' AND constraint_type = 'FOREIGN KEY'",
                Integer.class);
        assertTrue(fkCount >= 1, "Foreign key constraint must exist on verification_bulk_item_results");
    }

    @Test
    @DisplayName("Verify idempotency key constraint prevents duplicate submission on PostgreSQL")
    void testPostgresIdempotencyUniqueConstraint() {
        String operationId1 = "BOP-TEST-IDEMP-1-" + UUID.randomUUID();
        String operationId2 = "BOP-TEST-IDEMP-2-" + UUID.randomUUID();
        String idempKey = "IDEMP-" + UUID.randomUUID();

        // First insert succeeds
        jdbcTemplate.update(
                "INSERT INTO verification_bulk_operations " +
                        "(operation_id, action, status, total_items, processed_items, successful_items, failed_items, skipped_items, initiated_by_user_id, initiated_by_email, idempotency_key, created_at) " +
                        "VALUES (?, 'ASSIGN_REVIEWER', 'COMPLETED', 2, 2, 2, 0, 0, ?, 'test@hyrrapp.com', ?, NOW())",
                operationId1, testUserId, idempKey);

        // Second insert with same user and idempotency_key must fail due to unique index
        assertThrows(DataAccessException.class, () -> {
            jdbcTemplate.update(
                    "INSERT INTO verification_bulk_operations " +
                            "(operation_id, action, status, total_items, processed_items, successful_items, failed_items, skipped_items, initiated_by_user_id, initiated_by_email, idempotency_key, created_at) " +
                            "VALUES (?, 'ASSIGN_REVIEWER', 'PROCESSING', 2, 0, 0, 0, 0, ?, 'test@hyrrapp.com', ?, NOW())",
                    operationId2, testUserId, idempKey);
        });
    }

    @Test
    @DisplayName("Verify operation and item results persistence with partial success in PostgreSQL")
    void testPostgresPartialSuccessPersistence() {
        String operationId = "BOP-TEST-PARTIAL-" + UUID.randomUUID();

        Long opDbId = jdbcTemplate.queryForObject(
                "INSERT INTO verification_bulk_operations " +
                        "(operation_id, action, status, total_items, processed_items, successful_items, failed_items, skipped_items, initiated_by_user_id, initiated_by_email, created_at) " +
                        "VALUES (?, 'APPROVE', 'PARTIALLY_COMPLETED', 3, 3, 2, 1, 0, ?, 'test@hyrrapp.com', NOW()) RETURNING id",
                Long.class, operationId, testUserId);

        assertNotNull(opDbId);

        // Insert 2 SUCCESS items and 1 FAILED item
        jdbcTemplate.update(
                "INSERT INTO verification_bulk_item_results " +
                        "(bulk_operation_id, case_id, case_number, company_name, status, message, retry_eligible, created_at) " +
                        "VALUES (?, 101, 'CASE-101', 'Corp A', 'SUCCESS', NULL, false, NOW())",
                opDbId);

        jdbcTemplate.update(
                "INSERT INTO verification_bulk_item_results " +
                        "(bulk_operation_id, case_id, case_number, company_name, status, message, retry_eligible, created_at) " +
                        "VALUES (?, 102, 'CASE-102', 'Corp B', 'SUCCESS', NULL, false, NOW())",
                opDbId);

        jdbcTemplate.update(
                "INSERT INTO verification_bulk_item_results " +
                        "(bulk_operation_id, case_id, case_number, company_name, status, message, retry_eligible, created_at) " +
                        "VALUES (?, 103, 'CASE-103', 'Corp C', 'FAILED', 'Prerequisite stage unapproved', true, NOW())",
                opDbId);

        // Query back counts from PostgreSQL
        Integer successCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM verification_bulk_item_results WHERE bulk_operation_id = ? AND status = 'SUCCESS'",
                Integer.class, opDbId);
        assertEquals(2, successCount);

        Integer failedCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM verification_bulk_item_results WHERE bulk_operation_id = ? AND status = 'FAILED'",
                Integer.class, opDbId);
        assertEquals(1, failedCount);

        // Query retryable items
        List<Long> retryableCases = jdbcTemplate.query(
                "SELECT case_id FROM verification_bulk_item_results WHERE bulk_operation_id = ? AND status = 'FAILED' AND retry_eligible = true",
                (rs, rowNum) -> rs.getLong("case_id"), opDbId);
        assertEquals(1, retryableCases.size());
        assertEquals(103L, retryableCases.get(0));
    }

    @Test
    @DisplayName("Verify concurrent insertion of independent bulk operations in PostgreSQL")
    void testConcurrentBulkOperationsInsertion() throws InterruptedException {
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCounter = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    String opId = "BOP-CONC-" + UUID.randomUUID();
                    String idemp = "IDEMP-CONC-" + UUID.randomUUID();
                    jdbcTemplate.update(
                            "INSERT INTO verification_bulk_operations " +
                                    "(operation_id, action, status, total_items, processed_items, successful_items, failed_items, skipped_items, initiated_by_user_id, initiated_by_email, idempotency_key, created_at) " +
                                    "VALUES (?, 'ASSIGN_REVIEWER', 'COMPLETED', 1, 1, 1, 0, 0, ?, 'test@hyrrapp.com', ?, NOW())",
                            opId, testUserId, idemp);
                    successCounter.incrementAndGet();
                } catch (Exception e) {
                    System.err.println("Thread " + index + " failed: " + e.getMessage());
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "All concurrent tasks should complete within 10 seconds");
        assertEquals(threadCount, successCounter.get(), "All concurrent operations should successfully persist");
    }

    @Test
    @DisplayName("Verify cascade delete integrity between operation and item results in PostgreSQL")
    void testPostgresCascadeDelete() {
        String operationId = "BOP-CASCADE-" + UUID.randomUUID();

        Long opDbId = jdbcTemplate.queryForObject(
                "INSERT INTO verification_bulk_operations " +
                        "(operation_id, action, status, total_items, processed_items, successful_items, failed_items, skipped_items, initiated_by_user_id, initiated_by_email, created_at) " +
                        "VALUES (?, 'ESCALATE', 'COMPLETED', 1, 1, 1, 0, 0, ?, 'test@hyrrapp.com', NOW()) RETURNING id",
                Long.class, operationId, testUserId);

        jdbcTemplate.update(
                "INSERT INTO verification_bulk_item_results " +
                        "(bulk_operation_id, case_id, case_number, company_name, status, message, retry_eligible, created_at) " +
                        "VALUES (?, 999, 'CASE-999', 'Cascade Corp', 'SUCCESS', NULL, false, NOW())",
                opDbId);

        // Delete parent operation
        jdbcTemplate.update("DELETE FROM verification_bulk_operations WHERE id = ?", opDbId);

        // Verify child items were deleted via ON DELETE CASCADE
        Integer childCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM verification_bulk_item_results WHERE bulk_operation_id = ?",
                Integer.class, opDbId);
        assertEquals(0, childCount, "Child item results must be cascade deleted with parent operation");
    }
}
