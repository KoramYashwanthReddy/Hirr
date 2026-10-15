package com.hyrrapp.modules.company;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.*;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 21: PostgreSQL 18.4 Duplicate Detection & Idempotency Concurrency Integration Tests")
public class PostgresModule21DuplicateDetectionIntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private Long testCompanyIdA;
    private Long testCompanyIdB;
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
            config.setMaximumPoolSize(15);
            config.setMinimumIdle(3);
            config.setConnectionTimeout(5000);
            config.setAutoCommit(true);

            dataSource = new HikariDataSource(config);
            jdbcTemplate = new JdbcTemplate(dataSource);

            // Verify PostgreSQL connection and engine version
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"), "Must be connected to real PostgreSQL instance");

            // Seed test companies
            String suffix = UUID.randomUUID().toString().substring(0, 8);
            testCompanyIdA = jdbcTemplate.queryForObject(
                    "INSERT INTO companies (name, domain, business_registration_no, tax_id_ein, country, status, verification_status, created_at, updated_at) " +
                    "VALUES ('Acme Org A " + suffix + "', 'acme-a-" + suffix + ".com', 'REG-A-" + suffix + "', 'TAX-A-" + suffix + "', 'India', 'ACTIVE', 'VERIFIED', NOW(), NOW()) RETURNING id",
                    Long.class
            );

            testCompanyIdB = jdbcTemplate.queryForObject(
                    "INSERT INTO companies (name, domain, business_registration_no, tax_id_ein, country, status, verification_status, created_at, updated_at) " +
                    "VALUES ('Acme Org B " + suffix + "', 'acme-b-" + suffix + ".com', 'REG-B-" + suffix + "', 'TAX-B-" + suffix + "', 'India', 'PENDING', 'UNVERIFIED', NOW(), NOW()) RETURNING id",
                    Long.class
            );

            // Check if test user exists or seed one
            List<Long> userIds = jdbcTemplate.query(
                    "SELECT id FROM users WHERE email = 'admin-m21-dup@hyrrapp.com'",
                    (rs, rowNum) -> rs.getLong("id")
            );
            if (userIds.isEmpty()) {
                testUserId = jdbcTemplate.queryForObject(
                        "INSERT INTO users (email, name, first_name, last_name, role, password, active) " +
                        "VALUES ('admin-m21-dup@hyrrapp.com', 'Admin Dup', 'Admin', 'Dup', 'SUPER_ADMIN', 'pass', true) RETURNING id",
                        Long.class
                );
            } else {
                testUserId = userIds.get(0);
            }

            pgAvailable = true;
        } catch (Exception ex) {
            System.err.println("PostgreSQL not available for PostgresModule21DuplicateDetectionIntegrationTest: " + ex.getMessage());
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
    void checkPostgres() {
        Assumptions.assumeTrue(pgAvailable, "PostgreSQL 18.4 is not reachable - skipping integration tests");
    }

    @Test
    @DisplayName("PostgreSQL 18.4: Concurrent inserts with identical Idempotency-Key guarantee exactly one winner")
    void testConcurrentIdempotencyInserts() throws InterruptedException, ExecutionException {
        int threadCount = 10;
        String sharedKey = "idemp-concurrent-" + UUID.randomUUID();
        String opType = "COMPANY_REGISTRATION";
        String actor = "applicant-" + UUID.randomUUID() + "@hyrrapp.com";
        String reqHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger duplicateViolationCount = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                try {
                    barrier.await(); // Synchronize all threads to fire at the exact same microsecond
                    jdbcTemplate.update(
                            "INSERT INTO api_idempotency_records " +
                            "(idempotency_key, operation_type, actor_email, request_hash, status, created_at, expires_at) " +
                            "VALUES (?, ?, ?, ?, 'PENDING', NOW(), NOW() + INTERVAL '24 hours')",
                            sharedKey, opType, actor, reqHash
                    );
                    successCount.incrementAndGet();
                } catch (DataAccessException ex) {
                    if (ex.getMessage().contains("uk_api_idemp_key_op_actor") ||
                        ex.getMessage().contains("duplicate key") ||
                        ex.getMessage().contains("23505")) {
                        duplicateViolationCount.incrementAndGet();
                    } else {
                        throw new RuntimeException("Unexpected error", ex);
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }));
        }

        for (Future<?> f : futures) {
            f.get();
        }
        executor.shutdown();

        assertEquals(1, successCount.get(), "PostgreSQL unique constraint uk_api_idemp_key_op_actor must allow exactly ONE thread to insert");
        assertEquals(threadCount - 1, duplicateViolationCount.get(), "All other concurrent threads must receive duplicate key violation (23505)");

        // Verify winner status in PostgreSQL
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM api_idempotency_records WHERE idempotency_key = ? AND operation_type = ? AND actor_email = ?",
                String.class, sharedKey, opType, actor
        );
        assertEquals("PENDING", status);
    }

    @Test
    @DisplayName("PostgreSQL 18.4: Idempotent replay retrieves cached response payload and HTTP status code")
    void testIdempotentReplayPersistence() {
        String key = "idemp-replay-" + UUID.randomUUID();
        String opType = "STAGE_SUBMIT";
        String actor = "reviewer-" + UUID.randomUUID() + "@hyrrapp.com";
        String reqHash = "feedbeefcafebabefeedbeefcafebabefeedbeefcafebabefeedbeefcafebabe";
        String responsePayload = "{\"success\":true,\"stage\":\"BUSINESS_REGISTRATION\",\"status\":\"APPROVED\"}";

        // Step 1: Winner inserts and completes
        jdbcTemplate.update(
                "INSERT INTO api_idempotency_records " +
                "(idempotency_key, operation_type, actor_email, request_hash, status, response_status_code, response_payload, resource_id, created_at, expires_at) " +
                "VALUES (?, ?, ?, ?, 'COMPLETED', 200, ?, 'CASE-888', NOW(), NOW() + INTERVAL '24 hours')",
                key, opType, actor, reqHash, responsePayload
        );

        // Step 2: Subsequent request queries idempotency table
        List<String> payloads = jdbcTemplate.query(
                "SELECT response_payload FROM api_idempotency_records " +
                "WHERE idempotency_key = ? AND operation_type = ? AND actor_email = ? AND status = 'COMPLETED'",
                (rs, rowNum) -> rs.getString("response_payload"),
                key, opType, actor
        );

        assertFalse(payloads.isEmpty());
        assertEquals(responsePayload, payloads.get(0));
    }

    @Test
    @DisplayName("PostgreSQL 18.4: Duplicate Investigation persistence and status transition lifecycle")
    void testDuplicateInvestigationLifecycle() {
        String invNum = "DUP-INV-PG-" + UUID.randomUUID().toString().substring(0, 8);

        // 1. Insert investigation in DETECTED state
        Long invId = jdbcTemplate.queryForObject(
                "INSERT INTO company_duplicate_investigations " +
                "(investigation_number, candidate_company_id, matched_company_id, confidence, status, match_score, matched_identifiers, match_reasons, version, created_at, updated_at) " +
                "VALUES (?, ?, ?, 'EXACT_IDENTIFIER_MATCH', 'DETECTED', 85.50, 'business_registration_no', 'Exact match on registration number', 0, NOW(), NOW()) RETURNING id",
                Long.class, invNum, testCompanyIdB, testCompanyIdA
        );

        assertNotNull(invId);

        // 2. Transition to UNDER_REVIEW by assigning reviewer
        int updated = jdbcTemplate.update(
                "UPDATE company_duplicate_investigations " +
                "SET status = 'UNDER_REVIEW', assigned_reviewer_id = ?, version = version + 1, updated_at = NOW() " +
                "WHERE id = ? AND status = 'DETECTED' AND version = 0",
                testUserId, invId
        );
        assertEquals(1, updated);

        // 3. Resolve investigation as CONFIRMED_DUPLICATE
        int resolved = jdbcTemplate.update(
                "UPDATE company_duplicate_investigations " +
                "SET status = 'CONFIRMED_DUPLICATE', resolution_action = 'MARK_CONFIRMED_DUPLICATE', " +
                "    resolution_notes = 'Verified in MCA portal', resolved_by_id = ?, resolved_at = NOW(), " +
                "    version = version + 1, updated_at = NOW() " +
                "WHERE id = ? AND status = 'UNDER_REVIEW' AND version = 1",
                testUserId, invId
        );
        assertEquals(1, resolved);

        // 4. Verify terminal status in PostgreSQL
        String finalStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM company_duplicate_investigations WHERE id = ?",
                String.class, invId
        );
        assertEquals("CONFIRMED_DUPLICATE", finalStatus);
    }

    @Test
    @DisplayName("PostgreSQL 18.4: Legitimate reverification resolves investigation with ALLOW_REVERIFICATION")
    void testLegitimateReverificationResolution() {
        String invNum = "DUP-INV-REVERIF-" + UUID.randomUUID().toString().substring(0, 8);

        Long invId = jdbcTemplate.queryForObject(
                "INSERT INTO company_duplicate_investigations " +
                "(investigation_number, candidate_company_id, matched_company_id, confidence, status, match_score, matched_identifiers, match_reasons, version, created_at, updated_at) " +
                "VALUES (?, ?, ?, 'POSSIBLE_MATCH', 'DETECTED', 35.00, 'name', 'Previous verification expired after 12 months', 0, NOW(), NOW()) RETURNING id",
                Long.class, invNum, testCompanyIdB, testCompanyIdA
        );

        int resolved = jdbcTemplate.update(
                "UPDATE company_duplicate_investigations " +
                "SET status = 'RESOLVED', resolution_action = 'ALLOW_REVERIFICATION', " +
                "    resolution_notes = 'Re-verification authorized following annual certificate expiry', " +
                "    resolved_by_id = ?, resolved_at = NOW(), version = version + 1, updated_at = NOW() " +
                "WHERE id = ? AND status = 'DETECTED'",
                testUserId, invId
        );

        assertEquals(1, resolved);

        String finalStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM company_duplicate_investigations WHERE id = ?",
                String.class, invId
        );
        assertEquals("RESOLVED", finalStatus);
    }
}
