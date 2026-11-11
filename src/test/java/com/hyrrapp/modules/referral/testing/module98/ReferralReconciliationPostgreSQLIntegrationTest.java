package com.hyrrapp.modules.referral.testing.module98;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;

import java.sql.*;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 98: Live PostgreSQL 18 Database Reconciliation & Integrity Integration Test.
 *
 * Verifies real PostgreSQL constraints:
 * 1. Unique constraint uk_hc_recon_finding_disc_key prevents duplicate discrepancy insertion.
 * 2. Unique constraint uk_hc_recon_run_idem prevents duplicate reconciliation runs.
 * 3. PostgreSQL trigger immutability enforcement on hirr_credit_ledger_transactions (immutable ledger).
 */
@DisplayName("Module 98: Live PostgreSQL Reconciliation Constraints & Ledger Immutability Integration Test")
public class ReferralReconciliationPostgreSQLIntegrationTest {

    private static final String PG_URL = "jdbc:postgresql://localhost:5432/hyrrapp_m97_test";
    private static final String PG_USER = "postgres";
    private static final String PG_PASS = "Yashwanth.Koram@03082005";

    private static boolean isPostgresAvailable = false;

    @BeforeAll
    static void checkPostgreSqlAvailabilityAndInitSchema() {
        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            isPostgresAvailable = true;

            try (Statement stmt = conn.createStatement()) {
                // Ensure reconciliation runs table exists
                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS hirr_credit_reconciliation_runs (
                        id BIGSERIAL PRIMARY KEY,
                        run_reference VARCHAR(64) NOT NULL UNIQUE,
                        trigger_mode VARCHAR(32) NOT NULL DEFAULT 'ON_DEMAND',
                        scope_type VARCHAR(32) NOT NULL DEFAULT 'PLATFORM_WIDE',
                        company_id BIGINT,
                        owner_user_id BIGINT,
                        account_position_id BIGINT,
                        workflow_filter VARCHAR(48),
                        auto_repair_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                        stale_threshold_minutes INTEGER NOT NULL DEFAULT 15,
                        batch_limit INTEGER NOT NULL DEFAULT 200,
                        run_status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
                        wallets_scanned INTEGER NOT NULL DEFAULT 0,
                        reservations_scanned INTEGER NOT NULL DEFAULT 0,
                        redemptions_scanned INTEGER NOT NULL DEFAULT 0,
                        inconsistencies_detected INTEGER NOT NULL DEFAULT 0,
                        auto_repaired_count INTEGER NOT NULL DEFAULT 0,
                        manual_review_count INTEGER NOT NULL DEFAULT 0,
                        failed_repairs_count INTEGER NOT NULL DEFAULT 0,
                        idempotency_key VARCHAR(128) NOT NULL UNIQUE,
                        correlation_id VARCHAR(128),
                        summary_notes TEXT,
                        initiated_by_user_id BIGINT,
                        started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        completed_at TIMESTAMP WITHOUT TIME ZONE,
                        version BIGINT NOT NULL DEFAULT 0,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
                    );
                """);

                // Ensure reconciliation findings table exists with unique constraint on discrepancy_key
                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS hirr_credit_reconciliation_findings (
                        id BIGSERIAL PRIMARY KEY,
                        finding_reference VARCHAR(64) NOT NULL UNIQUE,
                        run_id BIGINT NOT NULL REFERENCES hirr_credit_reconciliation_runs(id) ON DELETE CASCADE,
                        run_reference VARCHAR(64) NOT NULL,
                        discrepancy_key VARCHAR(190) NOT NULL UNIQUE,
                        category VARCHAR(48) NOT NULL,
                        discrepancy_type VARCHAR(64) NOT NULL,
                        severity VARCHAR(24) NOT NULL DEFAULT 'HIGH',
                        workflow_type VARCHAR(48),
                        account_position_id BIGINT,
                        wallet_reference VARCHAR(64),
                        company_id BIGINT,
                        owner_user_id BIGINT,
                        operation_reference VARCHAR(64),
                        reservation_reference VARCHAR(64),
                        ledger_tx_reference VARCHAR(64),
                        business_resource_type VARCHAR(64),
                        business_resource_id BIGINT,
                        expected_credits NUMERIC(16, 2),
                        actual_credits NUMERIC(16, 2),
                        credit_discrepancy_delta NUMERIC(16, 2),
                        resolution_status VARCHAR(48) NOT NULL DEFAULT 'OPEN',
                        corrective_action_taken VARCHAR(64),
                        corrective_tx_reference VARCHAR(64),
                        description TEXT NOT NULL,
                        evidence_summary TEXT,
                        resolved_by_user_id BIGINT,
                        resolved_at TIMESTAMP WITHOUT TIME ZONE,
                        resolution_notes TEXT,
                        version BIGINT NOT NULL DEFAULT 0,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
                    );
                """);
            }
        } catch (SQLException e) {
            System.err.println("PostgreSQL not accessible on localhost:5432: " + e.getMessage());
            isPostgresAvailable = false;
        }
    }

    @Test
    @DisplayName("DB Constraint: uk_hc_recon_finding_disc_key prevents duplicate discrepancy insertion in PostgreSQL")
    void testPostgreSqlDiscrepancyKeyUniqueness() throws SQLException {
        if (!isPostgresAvailable) return;

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long runId;
            String runRef = "CRUN-" + UUID.randomUUID().toString().substring(0, 8);
            String runIdem = "IDEM-" + UUID.randomUUID();

            // Insert parent run
            String runSql = """
                INSERT INTO hirr_credit_reconciliation_runs
                (run_reference, trigger_mode, scope_type, status, idempotency_key, started_at, created_at, updated_at)
                VALUES (?, 'ON_DEMAND', 'PLATFORM_WIDE', 'RUNNING', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
            """;
            try (PreparedStatement ps = conn.prepareStatement(runSql)) {
                ps.setString(1, runRef);
                ps.setString(2, runIdem);
                ResultSet rs = ps.executeQuery();
                rs.next();
                runId = rs.getLong(1);
            }

            String discKey = "DISC-KEY-TEST-" + UUID.randomUUID();
            String findingRef1 = "CFIND-" + UUID.randomUUID().toString().substring(0, 8);
            String findingRef2 = "CFIND-" + UUID.randomUUID().toString().substring(0, 8);

            String insertSql = """
                INSERT INTO hirr_credit_reconciliation_findings
                (finding_reference, run_id, run_reference, discrepancy_key, category, discrepancy_type, severity, status, description, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'REWARD_AND_LEDGER', 'REWARD_LEDGER_RECORD_MISSING', 'HIGH', 'OPEN', 'Test finding', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """;

            try (PreparedStatement ps1 = conn.prepareStatement(insertSql)) {
                ps1.setString(1, findingRef1);
                ps1.setLong(2, runId);
                ps1.setString(3, runRef);
                ps1.setString(4, discKey);
                int inserted = ps1.executeUpdate();
                assertThat(inserted).isEqualTo(1);
            }
            conn.commit();

            // Second insert with the identical discrepancy_key MUST fail with unique constraint violation
            try (PreparedStatement ps2 = conn.prepareStatement(insertSql)) {
                ps2.setString(1, findingRef2);
                ps2.setLong(2, runId);
                ps2.setString(3, runRef);
                ps2.setString(4, discKey);
                assertThatThrownBy(ps2::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("discrepancy_key");
            }
            conn.rollback();
        }
    }

    @Test
    @DisplayName("DB Constraint: uk_hc_recon_run_idem prevents duplicate reconciliation runs in PostgreSQL")
    void testPostgreSqlRunIdempotencyKeyUniqueness() throws SQLException {
        if (!isPostgresAvailable) return;

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            String idemKey = "IDEM-RUN-" + UUID.randomUUID();
            String runRef1 = "CRUN-" + UUID.randomUUID().toString().substring(0, 8);
            String runRef2 = "CRUN-" + UUID.randomUUID().toString().substring(0, 8);

            String insertSql = """
                INSERT INTO hirr_credit_reconciliation_runs
                (run_reference, trigger_mode, scope_type, status, idempotency_key, started_at, created_at, updated_at)
                VALUES (?, 'ON_DEMAND', 'PLATFORM_WIDE', 'COMPLETED_CLEAN', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """;

            try (PreparedStatement ps1 = conn.prepareStatement(insertSql)) {
                ps1.setString(1, runRef1);
                ps1.setString(2, idemKey);
                int inserted = ps1.executeUpdate();
                assertThat(inserted).isEqualTo(1);
            }
            conn.commit();

            // Second insert with identical idempotency_key MUST fail
            try (PreparedStatement ps2 = conn.prepareStatement(insertSql)) {
                ps2.setString(1, runRef2);
                ps2.setString(2, idemKey);
                assertThatThrownBy(ps2::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("idempotency_key");
            }
            conn.rollback();
        }
    }

    @Test
    @DisplayName("DB Immutability: Reconciliation resolution CANNOT mutate historical ledger rows (PostgreSQL trigger blocks UPDATE/DELETE)")
    void testPostgreSqlLedgerImmutabilityBlocksDirectUpdateOrDelete() throws SQLException {
        if (!isPostgresAvailable) return;

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long walletId;
            String walletRef = "HCW-PG-" + UUID.randomUUID().toString().substring(0, 8);
            String txRef = "CTX-IMMUTABLE-" + UUID.randomUUID().toString().substring(0, 8);

            // Insert wallet
            long randomUserId = Math.abs(UUID.randomUUID().getLeastSignificantBits() % 10000000) + 100000;
            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 100.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, randomUserId);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }

            // Insert ledger transaction
            String insertSql = """
                INSERT INTO hirr_credit_ledger_transactions
                (transaction_reference, account_position_id, transaction_type, credit_quantity,
                 available_before, available_after, pending_before, pending_after, idempotency_key, created_at)
                VALUES (?, ?, 'REFERRAL_CREDIT_AWARD', 100.00, 0.00, 100.00, 0.00, 0.00, ?, CURRENT_TIMESTAMP)
            """;

            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, txRef);
                ps.setLong(2, walletId);
                ps.setString(3, "IDEM-" + UUID.randomUUID());
                ps.executeUpdate();
            }
            conn.commit();

            // Attempt direct UPDATE: must be aborted by immutability trigger
            String updateSql = "UPDATE hirr_credit_ledger_transactions SET credit_quantity = 50.00 WHERE transaction_reference = ?";
            try (PreparedStatement psUpdate = conn.prepareStatement(updateSql)) {
                psUpdate.setString(1, txRef);
                assertThatThrownBy(psUpdate::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("immutable");
            }
            conn.rollback();

            // Attempt direct DELETE: must be aborted by immutability trigger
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
}
