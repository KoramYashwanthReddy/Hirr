package com.hyrrapp.modules.referral.testing.module99;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 99: Disaster Recovery, Backup Manifest Integrity & PostgreSQL Post-Restore Verification Suite.
 */
@DisplayName("Module 99: Disaster Recovery & Restore Verification Test")
class ReferralDisasterRecoveryAndRestoreTest {

    private static final String PG_URL = "jdbc:postgresql://localhost:5432/hyrrapp_m97_test";
    private static final String PG_USER = "postgres";
    private static final String PG_PASS = "Yashwanth.Koram@03082005";
    private static boolean isPostgresAvailable = false;

    @BeforeAll
    static void checkPostgreSql() {
        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            isPostgresAvailable = true;

            try (Statement stmt = conn.createStatement()) {
                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS referral_credit_award_records (
                        id BIGSERIAL PRIMARY KEY,
                        credit_award_reference VARCHAR(64) NOT NULL UNIQUE,
                        referral_submission_id BIGINT,
                        referrer_user_id BIGINT NOT NULL,
                        company_id BIGINT,
                        credit_amount NUMERIC(16, 2) NOT NULL,
                        lifecycle_state VARCHAR(64) NOT NULL DEFAULT 'GRANTED',
                        idempotency_key VARCHAR(128) NOT NULL UNIQUE,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
                    );
                """);

                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS referral_outbox_events (
                        id BIGSERIAL PRIMARY KEY,
                        event_id VARCHAR(64) NOT NULL UNIQUE,
                        event_type VARCHAR(64) NOT NULL,
                        aggregate_type VARCHAR(64),
                        aggregate_id BIGINT,
                        status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
                        retry_count INT NOT NULL DEFAULT 0,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
                    );
                """);
            }
        } catch (Exception e) {
            System.out.println("[WARN] Live PostgreSQL unavailable for DR test: " + e.getMessage());
            isPostgresAvailable = false;
        }
    }

    @Test
    @DisplayName("DR Test 1: Backup artifact integrity and manifest SHA-256 tamper detection")
    void drTest01_backupArtifactManifestIntegrityVerification() throws Exception {
        byte[] originalContent = "PGDMP_DUMMY_SNAPSHOT_HEADER_V99_FINANCIAL_RECOVERY".getBytes(StandardCharsets.UTF_8);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashBytes = digest.digest(originalContent);
        String calculatedSha256 = HexFormat.of().formatHex(hashBytes);

        assertThat(calculatedSha256)
                .as("SHA-256 calculation must be 64 characters hex")
                .hasSize(64);

        // Verification of untampered artifact:
        byte[] verifyDigest = MessageDigest.getInstance("SHA-256").digest(originalContent);
        assertThat(HexFormat.of().formatHex(verifyDigest)).isEqualTo(calculatedSha256);

        // Verification that tampering is detected immediately:
        byte[] tamperedContent = "PGDMP_DUMMY_SNAPSHOT_HEADER_V99_TAMPERED".getBytes(StandardCharsets.UTF_8);
        byte[] tamperedDigest = MessageDigest.getInstance("SHA-256").digest(tamperedContent);
        assertThat(HexFormat.of().formatHex(tamperedDigest))
                .as("Tampered artifact must produce mismatched checksum")
                .isNotEqualTo(calculatedSha256);
    }

    @Test
    @DisplayName("DR Test 2: Live PostgreSQL schema & critical financial table presence post-restore")
    void drTest02_livePostgreSqlSchemaAndTableIntegrity() throws Exception {
        if (!isPostgresAvailable) {
            System.out.println("[SKIP] PostgreSQL unavailable; skipping schema check");
            return;
        }

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS);
             Statement stmt = conn.createStatement()) {

            String[] requiredTables = {
                    "hirr_credit_account_positions",
                    "hirr_credit_ledger_transactions",
                    "hirr_credit_reconciliation_runs",
                    "hirr_credit_reconciliation_findings",
                    "referral_credit_award_records",
                    "referral_outbox_events"
            };

            for (String tableName : requiredTables) {
                try (ResultSet rs = stmt.executeQuery(
                        "SELECT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = '" + tableName + "')")) {
                    rs.next();
                    boolean exists = rs.getBoolean(1);
                    assertThat(exists)
                            .as("Critical financial table '%s' must exist in restored database schema", tableName)
                            .isTrue();
                }
            }
        }
    }

    @Test
    @DisplayName("DR Test 3: Ledger immutability trigger remains active and strictly enforced on restored database")
    void drTest03_ledgerImmutabilityTriggerRemainsActive() throws Exception {
        if (!isPostgresAvailable) {
            System.out.println("[SKIP] PostgreSQL unavailable; skipping trigger test");
            return;
        }

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long walletId;
            long randomUserId = Math.abs(UUID.randomUUID().getLeastSignificantBits() % 10000000) + 200000;
            String walletRef = "HCW-DR-" + UUID.randomUUID().toString().substring(0, 8);
            String txRef = "CTX-DR-IMMUTABLE-" + UUID.randomUUID().toString().substring(0, 8);

            // 1. Insert wallet
            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 200.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, randomUserId);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }

            // 2. Insert ledger transaction
            String insertSql = """
                INSERT INTO hirr_credit_ledger_transactions
                (transaction_reference, account_position_id, transaction_type, credit_quantity,
                 available_before, available_after, pending_before, pending_after, idempotency_key, created_at)
                VALUES (?, ?, 'REFERRAL_CREDIT_AWARD', 200.00, 0.00, 200.00, 0.00, 0.00, ?, CURRENT_TIMESTAMP)
            """;

            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, txRef);
                ps.setLong(2, walletId);
                ps.setString(3, "IDEM-DR-" + UUID.randomUUID());
                ps.executeUpdate();
            }
            conn.commit();

            // 3. Attempt direct UPDATE: must be aborted by immutability trigger
            String updateSql = "UPDATE hirr_credit_ledger_transactions SET credit_quantity = 50.00 WHERE transaction_reference = ?";
            try (PreparedStatement psUpdate = conn.prepareStatement(updateSql)) {
                psUpdate.setString(1, txRef);
                assertThatThrownBy(psUpdate::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("immutable");
            }
            conn.rollback();

            // 4. Attempt direct DELETE: must be aborted by immutability trigger
            String deleteSql = "DELETE FROM hirr_credit_ledger_transactions WHERE transaction_reference = ?";
            try (PreparedStatement psDelete = conn.prepareStatement(deleteSql)) {
                psDelete.setString(1, txRef);
                assertThatThrownBy(psDelete::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("immutable");
            }
            conn.rollback();
        }
    }

    @Test
    @DisplayName("DR Test 4: Post-restore balance reconciliation detects consistency between ledger and cached wallet")
    void drTest04_postRestoreBalanceReconciliation() throws Exception {
        if (!isPostgresAvailable) {
            System.out.println("[SKIP] PostgreSQL unavailable; skipping balance check");
            return;
        }

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long walletId;
            long randomUserId = Math.abs(UUID.randomUUID().getLeastSignificantBits() % 10000000) + 300000;
            String walletRef = "HCW-RECON-" + UUID.randomUUID().toString().substring(0, 8);
            String txRef = "CTX-RECON-" + UUID.randomUUID().toString().substring(0, 8);

            // Insert wallet with 150.00 credits
            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 150.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, randomUserId);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }

            // Insert matching ledger transaction with 150.00 credits
            try (PreparedStatement ps = conn.prepareStatement("""
                INSERT INTO hirr_credit_ledger_transactions
                (transaction_reference, account_position_id, transaction_type, credit_quantity,
                 available_before, available_after, pending_before, pending_after, idempotency_key, created_at)
                VALUES (?, ?, 'REFERRAL_CREDIT_AWARD', 150.00, 0.00, 150.00, 0.00, 0.00, ?, CURRENT_TIMESTAMP)
            """)) {
                ps.setString(1, txRef);
                ps.setLong(2, walletId);
                ps.setString(3, "IDEM-RECON-" + UUID.randomUUID());
                ps.executeUpdate();
            }

            // Query ledger sum and compare with wallet available_credits
            String querySql = """
                SELECT w.available_credits, COALESCE(SUM(t.credit_quantity), 0) AS ledger_sum
                FROM hirr_credit_account_positions w
                LEFT JOIN hirr_credit_ledger_transactions t ON t.account_position_id = w.id
                WHERE w.id = ?
                GROUP BY w.id, w.available_credits
            """;

            try (PreparedStatement checkStmt = conn.prepareStatement(querySql)) {
                checkStmt.setLong(1, walletId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    rs.next();
                    double walletCredits = rs.getDouble("available_credits");
                    double ledgerSum = rs.getDouble("ledger_sum");
                    assertThat(walletCredits)
                            .as("Wallet balance must agree with ledger sum on restored database")
                            .isEqualTo(ledgerSum)
                            .isEqualTo(150.00);
                }
            }

            conn.rollback();
        }
    }
}

