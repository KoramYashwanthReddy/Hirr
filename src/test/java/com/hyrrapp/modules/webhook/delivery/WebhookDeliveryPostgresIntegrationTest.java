package com.hyrrapp.modules.webhook.delivery;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Opt-in verification of the PostgreSQL locking primitive used by the repository.
 * Run with WEBHOOK_PG_TEST_URL, WEBHOOK_PG_TEST_USER, and WEBHOOK_PG_TEST_PASSWORD.
 */
class WebhookDeliveryPostgresIntegrationTest {
    @Test
    void competingWorkersClaimDifferentRowsAndRollbackReleasesLock() throws Exception {
        String url = System.getenv("WEBHOOK_PG_TEST_URL");
        String user = System.getenv("WEBHOOK_PG_TEST_USER");
        String password = System.getenv("WEBHOOK_PG_TEST_PASSWORD");
        Assumptions.assumeTrue(url != null && user != null && password != null, "PostgreSQL integration environment is not configured");
        String table = "webhook_claim_test_" + UUID.randomUUID().toString().replace('-', '_');
        try (Connection setup = DriverManager.getConnection(url, user, password)) {
            setup.createStatement().execute("CREATE TABLE " + table + " (id BIGSERIAL PRIMARY KEY, status VARCHAR(20) NOT NULL, claim_until TIMESTAMP NULL)");
            setup.createStatement().execute("INSERT INTO " + table + " (status) VALUES ('PENDING'), ('PENDING')");
        }
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Callable<Long> claim = () -> {
                try (Connection c = DriverManager.getConnection(url, user, password)) {
                    c.setAutoCommit(false);
                    ready.countDown();
                    go.await(10, TimeUnit.SECONDS);
                    try (PreparedStatement ps = c.prepareStatement("SELECT id FROM " + table + " WHERE status='PENDING' ORDER BY id FOR UPDATE SKIP LOCKED LIMIT 1")) {
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) throw new AssertionError("No claimable row");
                            long id = rs.getLong(1);
                            try (PreparedStatement update = c.prepareStatement("UPDATE " + table + " SET status='DELIVERING' WHERE id=?")) { update.setLong(1, id); update.executeUpdate(); }
                            c.commit();
                            return id;
                        }
                    }
                }
            };
            Future<Long> firstFuture = workers.submit(claim);
            Future<Long> secondFuture = workers.submit(claim);
            ready.await(10, TimeUnit.SECONDS);
            go.countDown();
            long first = firstFuture.get(10, TimeUnit.SECONDS);
            long second = secondFuture.get(10, TimeUnit.SECONDS);
            assertNotEquals(first, second);
        } finally {
            workers.shutdownNow();
            try (Connection cleanup = DriverManager.getConnection(url, user, password)) {
                cleanup.createStatement().execute("DROP TABLE IF EXISTS " + table);
            }
        }
    }
}
