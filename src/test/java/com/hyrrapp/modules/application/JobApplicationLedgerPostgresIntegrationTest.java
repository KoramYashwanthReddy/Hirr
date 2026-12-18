package com.hyrrapp.modules.application;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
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

/**
 * Dedicated PostgreSQL integration test suite for V74.1 cumulative job application
 * submission ledger, job counter row-level locking, and application idempotency.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("V74.1: PostgreSQL Job Application Submission Ledger & Counter Concurrency Integration Tests")
public class JobApplicationLedgerPostgresIntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private Long testApplicantUserId1;
    private Long testApplicantUserId2;
    private Long testJobId;
    private boolean pgAvailable = false;

    @BeforeAll
    void initDataSource() {
        if (!PostgresTestEnvironment.isAvailable()) {
            pgAvailable = false;
            return;
        }

        try {
            dataSource = (HikariDataSource) PostgresTestEnvironment.getDataSource();
            jdbcTemplate = PostgresTestEnvironment.getJdbcTemplate();

            // Verify PostgreSQL connection
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"));

            // Apply baseline schema and prerequisite migrations if not already applied by Flyway:
            PostgresTestEnvironment.ensureBaseSchema();
            Integer ledgerExists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'job_application_submission_ledger'",
                    Integer.class);
            if (ledgerExists == null || ledgerExists == 0) {
                PostgresTestEnvironment.applyMigrationScripts(
                        "db/manual/V68_1__job_application_lifecycle_enhancements.sql",
                        "db/manual/V74_1__cumulative_job_application_submission_ledger.sql"
                );
            }

            // Seed test users
            testApplicantUserId1 = seedTestUser("applicant1_ledger_test@hyrrapp.com", "Applicant One");
            testApplicantUserId2 = seedTestUser("applicant2_ledger_test@hyrrapp.com", "Applicant Two");

            // Seed test job
            testJobId = jdbcTemplate.queryForObject(
                    "INSERT INTO job_postings (title, company, status, applications_count, created_at, updated_at) " +
                            "VALUES ('Senior Backend Engineer - Ledger Test', 'Ledger Corp', 'ACTIVE', 0, NOW(), NOW()) RETURNING id",
                    Long.class
            );

            pgAvailable = true;
        } catch (Exception e) {
            System.err.println("PostgreSQL setup failed for JobApplicationLedgerPostgresIntegrationTest: " + e.getMessage());
            pgAvailable = false;
        }
    }

    @AfterAll
    void tearDown() {
        if (jdbcTemplate != null && testJobId != null) {
            try {
                jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE job_id = ?", testJobId);
                jdbcTemplate.update("DELETE FROM job_applications WHERE job_id = ?", testJobId);
                jdbcTemplate.update("DELETE FROM job_postings WHERE id = ?", testJobId);
            } catch (Exception ignored) {}
        }
    }

    @BeforeEach
    void checkPg() {
        PostgresTestEnvironment.checkAvailability();
    }

    @Test
    @DisplayName("V74.1-01: Verify PostgreSQL schema, columns, check constraints, and indexes for submission ledger")
    void testV741LedgerSchemaAndConstraints() {
        // 1. Table existence
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'job_application_submission_ledger'",
                Integer.class);
        assertEquals(1, tableCount, "job_application_submission_ledger table must exist in PostgreSQL");

        // 2. Column existence
        List<String> columns = jdbcTemplate.query(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'job_application_submission_ledger'",
                (rs, rowNum) -> rs.getString("column_name"));
        assertTrue(columns.contains("id"));
        assertTrue(columns.contains("job_id"));
        assertTrue(columns.contains("application_id"));
        assertTrue(columns.contains("applicant_user_id"));
        assertTrue(columns.contains("idempotency_key_hash"));
        assertTrue(columns.contains("request_hash"));
        assertTrue(columns.contains("record_type"));
        assertTrue(columns.contains("submission_count"));
        assertTrue(columns.contains("submitted_at"));

        // 3. Partial unique indexes
        List<String> indexes = jdbcTemplate.query(
                "SELECT indexname FROM pg_indexes WHERE tablename = 'job_application_submission_ledger'",
                (rs, rowNum) -> rs.getString("indexname"));
        assertTrue(indexes.contains("uk_job_app_submission_idempotency"),
                "uk_job_app_submission_idempotency partial unique index must exist");
        assertTrue(indexes.contains("uk_job_app_submission_application"),
                "uk_job_app_submission_application partial unique index must exist");
        assertTrue(indexes.contains("uk_job_app_submission_baseline"),
                "uk_job_app_submission_baseline partial unique index must exist");
        assertTrue(indexes.contains("idx_job_app_submission_ledger_job"),
                "idx_job_app_submission_ledger_job composite index must exist");

        // 4. Check constraints
        List<String> checkConstraints = jdbcTemplate.query(
                "SELECT constraint_name FROM information_schema.check_constraints " +
                        "WHERE constraint_name IN ('chk_job_application_submission_ledger_count', 'chk_job_application_submission_ledger_type')",
                (rs, rowNum) -> rs.getString("constraint_name"));
        assertTrue(checkConstraints.contains("chk_job_application_submission_ledger_count"));
        assertTrue(checkConstraints.contains("chk_job_application_submission_ledger_type"));
    }

    @Test
    @DisplayName("V74.1-02: Verify baseline migration uniqueness constraint prevents duplicate baseline records")
    void testV741BaselineMigrationUniqueness() {
        Long tempJobId = jdbcTemplate.queryForObject(
                "INSERT INTO job_postings (title, company, status, applications_count, created_at, updated_at) " +
                        "VALUES ('Baseline Test Job', 'Baseline Corp', 'ACTIVE', 5, NOW(), NOW()) RETURNING id",
                Long.class);

        try {
            // First baseline record succeeds
            jdbcTemplate.update(
                    "INSERT INTO job_application_submission_ledger (job_id, record_type, submission_count, submitted_at) " +
                            "VALUES (?, 'BASELINE', 5, NOW())",
                    tempJobId);

            // Second baseline record for same job must violate uk_job_app_submission_baseline
            assertThrows(DataAccessException.class, () -> {
                jdbcTemplate.update(
                        "INSERT INTO job_application_submission_ledger (job_id, record_type, submission_count, submitted_at) " +
                                "VALUES (?, 'BASELINE', 5, NOW())",
                        tempJobId);
            });
        } finally {
            jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE job_id = ?", tempJobId);
            jdbcTemplate.update("DELETE FROM job_postings WHERE id = ?", tempJobId);
        }
    }

    @Test
    @DisplayName("V74.1-03: Concurrent submissions with identical Idempotency-Key guarantee exactly one winner in PostgreSQL")
    void testConcurrentSubmissionsSameIdempotencyKeySingleWinner() throws Exception {
        int threads = 10;
        String sharedKeyHash = "keyhash-" + UUID.randomUUID();
        String reqHash = "reqhash-" + UUID.randomUUID();

        CyclicBarrier barrier = new CyclicBarrier(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        AtomicInteger successCounter = new AtomicInteger(0);
        AtomicInteger duplicateViolationCounter = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int index = i;
            futures.add(executor.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    jdbcTemplate.update(
                            "INSERT INTO job_application_submission_ledger " +
                                    "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                                    "VALUES (?, ?, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                            testJobId, (long) (10000 + index), testApplicantUserId1, sharedKeyHash, reqHash
                    );
                    successCounter.incrementAndGet();
                } catch (DataAccessException ex) {
                    if (ex.getMessage().contains("uk_job_app_submission_idempotency") ||
                            ex.getMessage().contains("duplicate key") ||
                            ex.getMessage().contains("23505")) {
                        duplicateViolationCounter.incrementAndGet();
                    } else {
                        throw new RuntimeException("Unexpected exception: " + ex.getMessage(), ex);
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }));
        }

        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        executor.shutdown();

        assertEquals(1, successCounter.get(), "Exactly one concurrent thread must win insertion");
        assertEquals(threads - 1, duplicateViolationCounter.get(), "All other concurrent threads must receive 23505 unique violation");

        // Cleanup created row
        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE job_id = ? AND idempotency_key_hash = ?",
                testJobId, sharedKeyHash);
    }

    @Test
    @DisplayName("V74.1-04: Key reuse across different jobs is permitted by PostgreSQL partial unique index")
    void testKeyReuseAcrossDifferentJobsAllowed() {
        Long otherJobId = jdbcTemplate.queryForObject(
                "INSERT INTO job_postings (title, company, status, applications_count, created_at, updated_at) " +
                        "VALUES ('Other Job', 'Corp B', 'ACTIVE', 0, NOW(), NOW()) RETURNING id",
                Long.class);

        String sharedKeyHash = "reused-cross-job-" + UUID.randomUUID();
        String reqHash = "reqhash-" + UUID.randomUUID();

        try {
            // Insert for Job 1
            jdbcTemplate.update(
                    "INSERT INTO job_application_submission_ledger " +
                            "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                            "VALUES (?, 2001, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                    testJobId, testApplicantUserId1, sharedKeyHash, reqHash
            );

            // Insert for Job 2 with same key hash and same applicant
            int inserted = jdbcTemplate.update(
                    "INSERT INTO job_application_submission_ledger " +
                            "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                            "VALUES (?, 2002, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                    otherJobId, testApplicantUserId1, sharedKeyHash, reqHash
            );
            assertEquals(1, inserted, "Same key on a different job must not collide (ledger is job-scoped)");
        } finally {
            jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE idempotency_key_hash = ?", sharedKeyHash);
            jdbcTemplate.update("DELETE FROM job_postings WHERE id = ?", otherJobId);
        }
    }

    @Test
    @DisplayName("V74.1-05: Different applicants using same key string hash on same job are permitted")
    void testDifferentApplicantsSameJobSameKeyAllowed() {
        String sharedKeyHash = "shared-applicant-key-" + UUID.randomUUID();
        String reqHash = "reqhash-" + UUID.randomUUID();

        // Applicant 1 insert
        jdbcTemplate.update(
                "INSERT INTO job_application_submission_ledger " +
                        "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                        "VALUES (?, 3001, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                testJobId, testApplicantUserId1, sharedKeyHash, reqHash
        );

        // Applicant 2 insert with same key hash on same job
        int inserted = jdbcTemplate.update(
                "INSERT INTO job_application_submission_ledger " +
                        "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                        "VALUES (?, 3002, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                testJobId, testApplicantUserId2, sharedKeyHash, reqHash
        );
        assertEquals(1, inserted, "Different applicants using same key hash on the same job must not collide");

        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE idempotency_key_hash = ?", sharedKeyHash);
    }

    @Test
    @DisplayName("V74.1-06: Idempotent replay resolves previous application ID and detects payload conflict")
    void testReplayIntegrityMatchingAndConflictingPayload() {
        String keyHash = "replay-key-" + UUID.randomUUID();
        String originalReqHash = "original-req-hash-abc";
        String changedReqHash = "changed-req-hash-xyz";
        Long expectedAppId = 5555L;

        // Seed original submission
        jdbcTemplate.update(
                "INSERT INTO job_application_submission_ledger " +
                        "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                        "VALUES (?, ?, ?, ?, ?, 'SUBMISSION', 1, NOW())",
                testJobId, expectedAppId, testApplicantUserId1, keyHash, originalReqHash
        );

        // 1. Query for replay with matching request hash
        Long matchedAppId = jdbcTemplate.queryForObject(
                "SELECT application_id FROM job_application_submission_ledger " +
                        "WHERE job_id = ? AND applicant_user_id = ? AND idempotency_key_hash = ? AND request_hash = ?",
                Long.class, testJobId, testApplicantUserId1, keyHash, originalReqHash
        );
        assertEquals(expectedAppId, matchedAppId, "Replay with matching request hash must return original application ID");

        // 2. Query with conflicting request hash returns no row (triggers IdempotencyConflictException in service)
        Integer mismatchCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM job_application_submission_ledger " +
                        "WHERE job_id = ? AND applicant_user_id = ? AND idempotency_key_hash = ? AND request_hash = ?",
                Integer.class, testJobId, testApplicantUserId1, keyHash, changedReqHash
        );
        assertEquals(0, mismatchCount, "Mismatched request hash must not match existing ledger replay row");

        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE idempotency_key_hash = ?", keyHash);
    }

    @Test
    @DisplayName("V74.1-07: PostgreSQL row-level locking (SELECT FOR UPDATE) serializes concurrent counter increments without lost updates")
    void testRowLevelLockingAndAtomicCounterConcurrency() throws Exception {
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CyclicBarrier barrier = new CyclicBarrier(threads);
        List<Future<Void>> futures = new ArrayList<>();

        // Reset applications_count to 0
        jdbcTemplate.update("UPDATE job_postings SET applications_count = 0 WHERE id = ?", testJobId);

        for (int i = 0; i < threads; i++) {
            final int index = i;
            futures.add(executor.submit(() -> {
                try (Connection conn = dataSource.getConnection()) {
                    conn.setAutoCommit(false);
                    barrier.await(5, TimeUnit.SECONDS);

                    // Emulate JobApplicationServiceImpl: Lock parent job row with SELECT FOR UPDATE
                    int currentCount;
                    try (PreparedStatement lockStmt = conn.prepareStatement(
                            "SELECT applications_count FROM job_postings WHERE id = ? FOR UPDATE")) {
                        lockStmt.setLong(1, testJobId);
                        try (ResultSet rs = lockStmt.executeQuery()) {
                            assertTrue(rs.next(), "Job row must exist for lock");
                            currentCount = rs.getInt(1);
                        }
                    }

                    // Increment applications_count
                    try (PreparedStatement updateStmt = conn.prepareStatement(
                            "UPDATE job_postings SET applications_count = ? WHERE id = ?")) {
                        updateStmt.setInt(1, currentCount + 1);
                        updateStmt.setLong(2, testJobId);
                        updateStmt.executeUpdate();
                    }

                    // Insert corresponding ledger entry
                    try (PreparedStatement ledgerStmt = conn.prepareStatement(
                            "INSERT INTO job_application_submission_ledger " +
                                    "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                                    "VALUES (?, ?, ?, ?, ?, 'SUBMISSION', 1, NOW())")) {
                        ledgerStmt.setLong(1, testJobId);
                        ledgerStmt.setLong(2, (long) (90000 + index));
                        ledgerStmt.setLong(3, testApplicantUserId1);
                        ledgerStmt.setString(4, "conc-key-" + UUID.randomUUID());
                        ledgerStmt.setString(5, "hash");
                        ledgerStmt.executeUpdate();
                    }

                    conn.commit();
                    return null;
                }
            }));
        }

        for (Future<Void> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        executor.shutdown();

        // Verify that all 10 increments were serialized without lost updates
        Integer finalCount = jdbcTemplate.queryForObject(
                "SELECT applications_count FROM job_postings WHERE id = ?", Integer.class, testJobId);
        assertEquals(threads, finalCount, "All 10 concurrent increments must be preserved via SELECT FOR UPDATE serialization");

        Integer ledgerRowCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM job_application_submission_ledger WHERE job_id = ? AND record_type = 'SUBMISSION'",
                Integer.class, testJobId);
        assertEquals(threads, ledgerRowCount, "Exactly 10 submission ledger rows must commit atomically");

        // Cleanup
        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE job_id = ?", testJobId);
        jdbcTemplate.update("UPDATE job_postings SET applications_count = 0 WHERE id = ?", testJobId);
    }

    @Test
    @DisplayName("V74.1-08: Transaction rollback leaves no partial ledger row or counter increment in PostgreSQL")
    void testRollbackLeavesNoPartialLedgerOrCounterUpdate() throws Exception {
        String keyHash = "rollback-test-key-" + UUID.randomUUID();

        // Transaction 1: increments counter and inserts ledger, then encounters error and rolls back
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement updateStmt = conn.prepareStatement(
                    "UPDATE job_postings SET applications_count = applications_count + 1 WHERE id = ?")) {
                updateStmt.setLong(1, testJobId);
                updateStmt.executeUpdate();
            }

            try (PreparedStatement ledgerStmt = conn.prepareStatement(
                    "INSERT INTO job_application_submission_ledger " +
                            "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                            "VALUES (?, 8888, ?, ?, 'req-hash', 'SUBMISSION', 1, NOW())")) {
                ledgerStmt.setLong(1, testJobId);
                ledgerStmt.setLong(2, testApplicantUserId1);
                ledgerStmt.setString(3, keyHash);
                ledgerStmt.executeUpdate();
            }

            // Explicit rollback
            conn.rollback();
        }

        // Verify ledger row does not exist
        Integer ledgerCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM job_application_submission_ledger WHERE idempotency_key_hash = ?",
                Integer.class, keyHash);
        assertEquals(0, ledgerCount, "Rolled back transaction must leave no ledger entry in PostgreSQL");

        // Verify counter is not incremented
        Integer currentJobCount = jdbcTemplate.queryForObject(
                "SELECT applications_count FROM job_postings WHERE id = ?", Integer.class, testJobId);
        assertEquals(0, currentJobCount, "Rolled back transaction must leave counter unincremented");

        // Transaction 2: Retry succeeds
        jdbcTemplate.update(
                "INSERT INTO job_application_submission_ledger " +
                        "(job_id, application_id, applicant_user_id, idempotency_key_hash, request_hash, record_type, submission_count, submitted_at) " +
                        "VALUES (?, 8889, ?, ?, 'req-hash', 'SUBMISSION', 1, NOW())",
                testJobId, testApplicantUserId1, keyHash
        );

        Integer committedCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM job_application_submission_ledger WHERE idempotency_key_hash = ?",
                Integer.class, keyHash);
        assertEquals(1, committedCount, "Subsequent retry must successfully commit");

        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE idempotency_key_hash = ?", keyHash);
    }

    @Test
    @DisplayName("V74.1-09: Candidate withdrawal preserves cumulative applications count and ledger history")
    void testWithdrawalPreservesCumulativeSubmissionCount() {
        // Create an application row
        Long appId = jdbcTemplate.queryForObject(
                "INSERT INTO job_applications (job_id, user_id, company_name, job_title, applied_date, status, created_at, updated_at) " +
                        "VALUES (?, ?, 'Ledger Corp', 'Engineer', CURRENT_DATE, 'APPLIED', NOW(), NOW()) RETURNING id",
                Long.class, testJobId, testApplicantUserId1
        );

        // Initial count increment and ledger recording
        jdbcTemplate.update("UPDATE job_postings SET applications_count = applications_count + 1 WHERE id = ?", testJobId);
        jdbcTemplate.update(
                "INSERT INTO job_application_submission_ledger " +
                        "(job_id, application_id, applicant_user_id, record_type, submission_count, submitted_at) " +
                        "VALUES (?, ?, ?, 'SUBMISSION', 1, NOW())",
                testJobId, appId, testApplicantUserId1
        );

        Integer beforeWithdrawCount = jdbcTemplate.queryForObject(
                "SELECT applications_count FROM job_postings WHERE id = ?", Integer.class, testJobId);

        // Candidate withdraws application
        jdbcTemplate.update("UPDATE job_applications SET status = 'WITHDRAWN', withdrawn_at = NOW() WHERE id = ?", appId);

        // Verify count and ledger are NOT decremented (cumulative submission rule)
        Integer afterWithdrawCount = jdbcTemplate.queryForObject(
                "SELECT applications_count FROM job_postings WHERE id = ?", Integer.class, testJobId);
        assertEquals(beforeWithdrawCount, afterWithdrawCount,
                "Withdrawal must never decrement the cumulative job applications count");

        Integer ledgerRows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM job_application_submission_ledger WHERE application_id = ?",
                Integer.class, appId);
        assertEquals(1, ledgerRows, "Ledger entry must survive application withdrawal");

        // Clean up
        jdbcTemplate.update("DELETE FROM job_application_submission_ledger WHERE application_id = ?", appId);
        jdbcTemplate.update("DELETE FROM job_applications WHERE id = ?", appId);
        jdbcTemplate.update("UPDATE job_postings SET applications_count = 0 WHERE id = ?", testJobId);
    }

    private Long seedTestUser(String email, String name) {
        List<Long> ids = jdbcTemplate.query("SELECT id FROM users WHERE email = ?",
                (rs, rowNum) -> rs.getLong("id"), email);
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        return jdbcTemplate.queryForObject(
                "INSERT INTO users (email, name, first_name, last_name, password, role, active) " +
                        "VALUES (?, ?, 'Test', 'Applicant', 'hash', 'USER', true) RETURNING id",
                Long.class, email, name
        );
    }
}
