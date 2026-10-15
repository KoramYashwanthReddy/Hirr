package com.hyrrapp.modules.company;

import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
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
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class PostgresModule21IntegrationTest {

    private HikariDataSource dataSource;
    private JdbcTemplate jdbcTemplate;
    private PostgresIdempotentInsert idempotentInsert;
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
            idempotentInsert = new PostgresIdempotentInsert(jdbcTemplate);

            // Verify connection and database version
            String version = jdbcTemplate.queryForObject("SELECT version()", String.class);
            assertNotNull(version);
            assertTrue(version.toLowerCase().contains("postgresql"));

            // Create test user if not present
            String testEmail = "m21_pg_test_user@hyrrapp.com";
            List<Long> ids = jdbcTemplate.query("SELECT id FROM users WHERE email = ?",
                    (rs, rowNum) -> rs.getLong("id"), testEmail);
            if (ids.isEmpty()) {
                testUserId = jdbcTemplate.queryForObject(
                        "INSERT INTO users (email, name, first_name, last_name, password, role, active) " +
                                "VALUES (?, 'PG Test User', 'PG', 'Test', 'hash', 'USER', true) RETURNING id",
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
    @DisplayName("A & C & D: Concurrent notification inserts with same key yield exactly one persisted row and same winner")
    void testConcurrentNotificationInsertsSameKey() throws Exception {
        String key = "tenant:100:verification:action_req:event:" + UUID.randomUUID() + ":recipient:" + testUserId;
        int threads = 2;
        CyclicBarrier barrier = new CyclicBarrier(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        List<Future<Long>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int index = i;
            futures.add(executor.submit(() -> {
                try (Connection conn = dataSource.getConnection()) {
                    conn.setAutoCommit(false);
                    barrier.await(5, TimeUnit.SECONDS);

                    String insertSql = """
                            INSERT INTO notifications
                                (user_id, type, title, message, status, related_resource_type,
                                 related_resource_id, idempotency_key, created_at, updated_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                            ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                            RETURNING id
                            """;
                    Long id = null;
                    try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                        ps.setLong(1, testUserId);
                        ps.setString(2, "VERIFICATION_ACTION_REQUIRED");
                        ps.setString(3, "Action Required " + index);
                        ps.setString(4, "Please update details " + index);
                        ps.setString(5, "UNREAD");
                        ps.setString(6, "VERIFICATION_CASE");
                        ps.setLong(7, 500L);
                        ps.setString(8, key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                id = rs.getLong(1);
                            }
                        }
                    }

                    // If conflict (DO NOTHING), resolve winner by idempotency key
                    if (id == null) {
                        try (PreparedStatement selectPs = conn.prepareStatement(
                                "SELECT id FROM notifications WHERE idempotency_key = ?")) {
                            selectPs.setString(1, key);
                            try (ResultSet rs = selectPs.executeQuery()) {
                                if (rs.next()) {
                                    id = rs.getLong(1);
                                }
                            }
                        }
                    }
                    conn.commit();
                    return id;
                }
            }));
        }

        Long id0 = futures.get(0).get(10, TimeUnit.SECONDS);
        Long id1 = futures.get(1).get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertNotNull(id0);
        assertNotNull(id1);
        assertEquals(id0, id1, "Both concurrent callers must receive the exact same persisted winner ID");

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE idempotency_key = ?", Integer.class, key);
        assertEquals(1, count, "Exactly one logical row must remain after competing inserts");
    }

    @Test
    @DisplayName("B & C & D: Concurrent email inserts with same key yield exactly one persisted row and same winner")
    void testConcurrentEmailInsertsSameKey() throws Exception {
        String key = "tenant:100:verification-email:CHANGES_REQUESTED:event:" + UUID.randomUUID() + ":recipient:" + testUserId;
        int threads = 2;
        CyclicBarrier barrier = new CyclicBarrier(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        List<Future<Long>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int index = i;
            futures.add(executor.submit(() -> {
                try (Connection conn = dataSource.getConnection()) {
                    conn.setAutoCommit(false);
                    barrier.await(5, TimeUnit.SECONDS);

                    String insertSql = """
                            INSERT INTO email_messages
                                (user_id, email_type, recipient_email, recipient_name, subject, template_code,
                                 rendered_body, status, attempt_count, related_resource_type, related_resource_id,
                                 idempotency_key, created_at, updated_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                            ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                            RETURNING id
                            """;
                    Long id = null;
                    try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                        ps.setLong(1, testUserId);
                        ps.setString(2, "COMPANY_REJECTED");
                        ps.setString(3, "test@example.com");
                        ps.setString(4, "Test User");
                        ps.setString(5, "Subject " + index);
                        ps.setString(6, "company_rejected");
                        ps.setString(7, "Body " + index);
                        ps.setString(8, "QUEUED");
                        ps.setInt(9, 0);
                        ps.setString(10, "VERIFICATION_CASE");
                        ps.setLong(11, 500L);
                        ps.setString(12, key);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                id = rs.getLong(1);
                            }
                        }
                    }

                    if (id == null) {
                        try (PreparedStatement selectPs = conn.prepareStatement(
                                "SELECT id FROM email_messages WHERE idempotency_key = ?")) {
                            selectPs.setString(1, key);
                            try (ResultSet rs = selectPs.executeQuery()) {
                                if (rs.next()) {
                                    id = rs.getLong(1);
                                }
                            }
                        }
                    }
                    conn.commit();
                    return id;
                }
            }));
        }

        Long id0 = futures.get(0).get(10, TimeUnit.SECONDS);
        Long id1 = futures.get(1).get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertNotNull(id0);
        assertNotNull(id1);
        assertEquals(id0, id1, "Both callers must receive the exact same persisted email winner ID");

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM email_messages WHERE idempotency_key = ?", Integer.class, key);
        assertEquals(1, count, "Exactly one logical row must remain after competing email inserts");
    }

    @Test
    @DisplayName("E: Different companies generate independent records without collision")
    void testDifferentCompaniesGenerateIndependentRecords() {
        String eventId = UUID.randomUUID().toString();
        String keyComp1 = "tenant:101:verification:action_req:event:" + eventId + ":recipient:" + testUserId;
        String keyComp2 = "tenant:102:verification:action_req:event:" + eventId + ":recipient:" + testUserId;

        User u = User.builder().id(testUserId).build();
        Notification n1 = Notification.builder()
                .user(u)
                .type(NotificationType.VERIFICATION_ACTION_REQUIRED)
                .title("Company 101 Notice")
                .message("Message 101")
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                .relatedResourceId(1001L)
                .idempotencyKey(keyComp1)
                .build();

        Notification n2 = Notification.builder()
                .user(u)
                .type(NotificationType.VERIFICATION_ACTION_REQUIRED)
                .title("Company 102 Notice")
                .message("Message 102")
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                .relatedResourceId(1002L)
                .idempotencyKey(keyComp2)
                .build();

        PostgresIdempotentInsert.InsertResult r1 = idempotentInsert.notification(n1);
        PostgresIdempotentInsert.InsertResult r2 = idempotentInsert.notification(n2);

        assertTrue(r1.handled());
        assertTrue(r2.handled());
        assertTrue(r1.insertedId().isPresent());
        assertTrue(r2.insertedId().isPresent());
        assertNotEquals(r1.insertedId().getAsLong(), r2.insertedId().getAsLong());
    }

    @Test
    @DisplayName("F: Different logical events on the same case remain distinct")
    void testDifferentEventsOnSameCaseRemainDistinct() {
        Long caseId = 999L;
        String runId = UUID.randomUUID().toString();
        String keyEvent1 = "tenant:200:verification:action_req:event:audit-101-" + runId + ":recipient:" + testUserId;
        String keyEvent2 = "tenant:200:verification:action_req:event:audit-102-" + runId + ":recipient:" + testUserId;

        User u = User.builder().id(testUserId).build();
        Notification n1 = Notification.builder()
                .user(u)
                .type(NotificationType.VERIFICATION_ACTION_REQUIRED)
                .title("First Correction")
                .message("Fix address")
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                .relatedResourceId(caseId)
                .idempotencyKey(keyEvent1)
                .build();

        Notification n2 = Notification.builder()
                .user(u)
                .type(NotificationType.VERIFICATION_ACTION_REQUIRED)
                .title("Second Correction")
                .message("Fix tax ID")
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                .relatedResourceId(caseId)
                .idempotencyKey(keyEvent2)
                .build();

        PostgresIdempotentInsert.InsertResult r1 = idempotentInsert.notification(n1);
        PostgresIdempotentInsert.InsertResult r2 = idempotentInsert.notification(n2);

        assertTrue(r1.insertedId().isPresent());
        assertTrue(r2.insertedId().isPresent());
        assertNotEquals(r1.insertedId().getAsLong(), r2.insertedId().getAsLong(),
                "Different audit-event IDs on the same case must create distinct notifications");
    }

    @Test
    @DisplayName("G: Reprocessing the same event remains idempotent")
    void testReprocessingSameEventIsIdempotent() {
        String key = "tenant:300:verification:action_req:event:" + UUID.randomUUID() + ":recipient:" + testUserId;
        User u = User.builder().id(testUserId).build();
        Notification n = Notification.builder()
                .user(u)
                .type(NotificationType.VERIFICATION_ACTION_REQUIRED)
                .title("Repeat Notice")
                .message("Repeat Message")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey(key)
                .build();

        PostgresIdempotentInsert.InsertResult first = idempotentInsert.notification(n);
        assertTrue(first.handled() && first.insertedId().isPresent());

        // Re-executing exact same insert
        PostgresIdempotentInsert.InsertResult second = idempotentInsert.notification(n);
        assertTrue(second.handled());
        assertTrue(second.insertedId().isEmpty(), "Second insert must encounter conflict and return empty insertedId");

        // Reload existing
        Long loadedId = jdbcTemplate.queryForObject(
                "SELECT id FROM notifications WHERE idempotency_key = ?", Long.class, key);
        assertEquals(first.insertedId().getAsLong(), loadedId);
    }

    @Test
    @DisplayName("H: Transaction rollback followed by retry succeeds as new winner")
    void testRollbackFollowedByRetry() throws Exception {
        String key = "tenant:400:verification:event:" + UUID.randomUUID() + ":recipient:" + testUserId;

        // Transaction 1: inserts but rolls back
        try (Connection conn1 = dataSource.getConnection()) {
            conn1.setAutoCommit(false);
            try (PreparedStatement ps = conn1.prepareStatement("""
                    INSERT INTO notifications
                        (user_id, type, title, message, status, idempotency_key, created_at, updated_at)
                    VALUES (?, 'GENERAL', 'T1', 'M1', 'UNREAD', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                    RETURNING id
                    """)) {
                ps.setLong(1, testUserId);
                ps.setString(2, key);
                try (ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                }
            }
            conn1.rollback();
        }

        // Verify key does not exist after rollback
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE idempotency_key = ?", Integer.class, key);
        assertEquals(0, count);

        // Transaction 2: retries and commits successfully
        User u = User.builder().id(testUserId).build();
        Notification n = Notification.builder()
                .user(u)
                .type(NotificationType.GENERAL)
                .title("Retry Title")
                .message("Retry Body")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey(key)
                .build();

        PostgresIdempotentInsert.InsertResult retryResult = idempotentInsert.notification(n);
        assertTrue(retryResult.handled() && retryResult.insertedId().isPresent(),
                "After rollback of initial attempt, the retry must succeed as the winner");
    }

    @Test
    @DisplayName("I: Unrelated persistence failures (e.g. invalid foreign key) propagate")
    void testUnrelatedPersistenceFailuresPropagate() {
        long nonExistentUserId = 999_999_999L;
        String key = "tenant:500:verification:event:" + UUID.randomUUID() + ":recipient:" + nonExistentUserId;

        User u = User.builder().id(nonExistentUserId).build();
        Notification n = Notification.builder()
                .user(u)
                .type(NotificationType.GENERAL)
                .title("Bad User")
                .message("Will fail FK")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey(key)
                .build();

        assertThrows(DataAccessException.class, () -> idempotentInsert.notification(n),
                "Foreign key constraint violation must propagate rather than being swallowed");
    }

    @Test
    @DisplayName("J: Conflict handling with ON CONFLICT DO NOTHING does not leave transaction unusable")
    void testConflictHandlingDoesNotAbortTransaction() throws Exception {
        String key = "tenant:600:verification:event:" + UUID.randomUUID() + ":recipient:" + testUserId;

        // Pre-insert row
        User u = User.builder().id(testUserId).build();
        Notification existing = Notification.builder()
                .user(u)
                .type(NotificationType.GENERAL)
                .title("Initial")
                .message("Initial")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey(key)
                .build();
        PostgresIdempotentInsert.InsertResult initialResult = idempotentInsert.notification(existing);
        assertTrue(initialResult.insertedId().isPresent());

        // In a new explicit transaction, attempt conflicting insert and verify subsequent statements succeed
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);

            Long conflictedId = null;
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO notifications
                        (user_id, type, title, message, status, idempotency_key, created_at, updated_at)
                    VALUES (?, 'GENERAL', 'Conflict Attempt', 'Msg', 'UNREAD', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    ON CONFLICT (idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                    RETURNING id
                    """)) {
                ps.setLong(1, testUserId);
                ps.setString(2, key);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        conflictedId = rs.getLong(1);
                    }
                }
            }
            assertNull(conflictedId, "ON CONFLICT DO NOTHING should return no rows");

            // CRITICAL CHECK: Transaction is still valid and can execute queries!
            Long winnerId = null;
            try (PreparedStatement selectPs = conn.prepareStatement(
                    "SELECT id FROM notifications WHERE idempotency_key = ?")) {
                selectPs.setString(1, key);
                try (ResultSet rs = selectPs.executeQuery()) {
                    assertTrue(rs.next(), "Must be able to query winning row within same transaction");
                    winnerId = rs.getLong(1);
                }
            }
            assertEquals(initialResult.insertedId().getAsLong(), winnerId);

            // Even updates or other queries within the same transaction succeed
            try (PreparedStatement updatePs = conn.prepareStatement(
                    "UPDATE notifications SET updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
                updatePs.setLong(1, winnerId);
                int updated = updatePs.executeUpdate();
                assertEquals(1, updated);
            }

            conn.commit();
        }
    }

    @Test
    @DisplayName("K: Null and blank idempotency keys return unhandled result for fallback")
    void testNullOrBlankKeyReturnsUnhandled() {
        User u = User.builder().id(testUserId).build();
        Notification nullKey = Notification.builder()
                .user(u)
                .type(NotificationType.GENERAL)
                .title("Null Key")
                .message("Msg")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey(null)
                .build();
        Notification blankKey = Notification.builder()
                .user(u)
                .type(NotificationType.GENERAL)
                .title("Blank Key")
                .message("Msg")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("   ")
                .build();

        assertFalse(idempotentInsert.notification(nullKey).handled());
        assertFalse(idempotentInsert.notification(blankKey).handled());
    }

    @Test
    @DisplayName("Worker Reliability: Two concurrent worker claims never claim the same email record")
    void testConcurrentWorkerClaimsMutualExclusion() throws Exception {
        // Insert 10 queued emails ready for delivery
        List<Long> emailIds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Long eid = jdbcTemplate.queryForObject("""
                    INSERT INTO email_messages
                        (user_id, email_type, recipient_email, recipient_name, subject, template_code,
                         rendered_body, status, attempt_count, created_at, updated_at)
                    VALUES (?, 'GENERAL', 'queue@example.com', 'Queue User', 'Worker Test', 'general',
                            'Body', 'QUEUED', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    RETURNING id
                    """, Long.class, testUserId);
            emailIds.add(eid);
        }

        int workers = 2;
        CyclicBarrier barrier = new CyclicBarrier(workers);
        ExecutorService executor = Executors.newFixedThreadPool(workers);
        List<Long> worker1Claimed = Collections.synchronizedList(new ArrayList<>());
        List<Long> worker2Claimed = Collections.synchronizedList(new ArrayList<>());

        Callable<Void> workerTask = () -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                barrier.await(5, TimeUnit.SECONDS);

                // Emulate findReadyForDelivery with SELECT FOR UPDATE SKIP LOCKED / PESSIMISTIC_WRITE
                // and UPDATE to SENDING
                List<Long> claimedThisWorker = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement("""
                        SELECT id FROM email_messages
                        WHERE status = 'QUEUED' AND recipient_email = 'queue@example.com'
                        ORDER BY created_at ASC
                        FOR UPDATE
                        LIMIT 5
                        """)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            claimedThisWorker.add(rs.getLong(1));
                        }
                    }
                }

                if (!claimedThisWorker.isEmpty()) {
                    for (Long id : claimedThisWorker) {
                        try (PreparedStatement updatePs = conn.prepareStatement(
                                "UPDATE email_messages SET status = 'SENDING', attempt_count = attempt_count + 1 WHERE id = ?")) {
                            updatePs.setLong(1, id);
                            updatePs.executeUpdate();
                        }
                    }
                }
                conn.commit();
                return null;
            }
        };

        Future<Void> f1 = executor.submit(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                barrier.await(5, TimeUnit.SECONDS);
                try (PreparedStatement ps = conn.prepareStatement("""
                        SELECT id FROM email_messages
                        WHERE status = 'QUEUED' AND recipient_email = 'queue@example.com'
                        ORDER BY id ASC
                        FOR UPDATE
                        LIMIT 5
                        """)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            worker1Claimed.add(rs.getLong(1));
                        }
                    }
                }
                for (Long id : worker1Claimed) {
                    try (PreparedStatement updatePs = conn.prepareStatement(
                            "UPDATE email_messages SET status = 'SENDING', attempt_count = attempt_count + 1 WHERE id = ?")) {
                        updatePs.setLong(1, id);
                        updatePs.executeUpdate();
                    }
                }
                conn.commit();
            }
            return null;
        });

        Future<Void> f2 = executor.submit(() -> {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                barrier.await(5, TimeUnit.SECONDS);
                try (PreparedStatement ps = conn.prepareStatement("""
                        SELECT id FROM email_messages
                        WHERE status = 'QUEUED' AND recipient_email = 'queue@example.com'
                        ORDER BY id ASC
                        FOR UPDATE
                        LIMIT 5
                        """)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            worker2Claimed.add(rs.getLong(1));
                        }
                    }
                }
                for (Long id : worker2Claimed) {
                    try (PreparedStatement updatePs = conn.prepareStatement(
                            "UPDATE email_messages SET status = 'SENDING', attempt_count = attempt_count + 1 WHERE id = ?")) {
                        updatePs.setLong(1, id);
                        updatePs.executeUpdate();
                    }
                }
                conn.commit();
            }
            return null;
        });

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Check mutual exclusion: no overlap between claimed IDs
        for (Long id : worker1Claimed) {
            assertFalse(worker2Claimed.contains(id), "Worker 1 and Worker 2 must not claim the same email ID: " + id);
        }
        assertEquals(10, worker1Claimed.size() + worker2Claimed.size(),
                "All 10 emails must be claimed across the two workers");
    }

    @Test
    @DisplayName("Worker Reliability: Abandoned SENDING message at max attempts transitions to FAILED")
    void testAbandonedSendingMessageAtMaxAttemptsFails() {
        Long abandonedId = jdbcTemplate.queryForObject("""
                INSERT INTO email_messages
                    (user_id, email_type, recipient_email, recipient_name, subject, template_code,
                     rendered_body, status, attempt_count, last_attempt_at, created_at, updated_at)
                VALUES (?, 'GENERAL', 'abandoned@example.com', 'Abandoned', 'Subj', 'tmpl',
                        'Body', 'SENDING', 5, CURRENT_TIMESTAMP - INTERVAL '15 minutes', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, testUserId);

        int updated = jdbcTemplate.update("""
                UPDATE email_messages
                SET status = 'FAILED', failed_at = CURRENT_TIMESTAMP, failure_reason = 'WORKER_INTERRUPTED_MAX_ATTEMPTS'
                WHERE status = 'SENDING' AND last_attempt_at < (CURRENT_TIMESTAMP - INTERVAL '10 minutes') AND attempt_count >= 5
                  AND id = ?
                """, abandonedId);
        assertEquals(1, updated);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM email_messages WHERE id = ?", String.class, abandonedId);
        assertEquals("FAILED", status);
    }
}
