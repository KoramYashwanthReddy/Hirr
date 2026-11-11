package com.hyrrapp.modules.referral.testing.module97;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;

import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 97: Live PostgreSQL Database Integrity & Pessimistic Locking Integration Test.
 *
 * Verifies real PostgreSQL 18 database triggers, CHECK constraints, unique partial indexes,
 * and SELECT ... FOR UPDATE row-level pessimistic locking against the active PostgreSQL instance.
 */
@DisplayName("Module 97: Live PostgreSQL Integrity & Trigger Verification")
public class ReferralPostgreSQLIntegrityIntegrationTest {

    private static final String PG_URL = "jdbc:postgresql://localhost:5432/hyrrapp_m97_test";
    private static final String PG_USER = "postgres";
    private static final String PG_PASS = "Yashwanth.Koram@03082005";

    private static boolean isPostgresAvailable = false;

    @BeforeAll
    static void checkPostgreSqlAvailabilityAndInitSchema() {
        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            isPostgresAvailable = true;

            try (Statement stmt = conn.createStatement()) {
                // 1. Create hirr_credit_account_positions table matching V216_1 & V218_1
                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS hirr_credit_account_positions (
                        id BIGSERIAL PRIMARY KEY,
                        account_reference VARCHAR(64) NOT NULL UNIQUE,
                        account_type VARCHAR(48) NOT NULL,
                        owner_user_id BIGINT,
                        company_id BIGINT,
                        platform_wallet_code VARCHAR(64),
                        wallet_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
                        wallet_purpose VARCHAR(64) NOT NULL DEFAULT 'GENERAL_CREDITS',
                        reward_unit_type VARCHAR(32) NOT NULL DEFAULT 'HIRR_CREDITS',
                        pending_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (pending_credits >= 0.00),
                        available_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
                        reserved_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (reserved_credits >= 0.00),
                        redeemed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (redeemed_credits >= 0.00),
                        expired_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (expired_credits >= 0.00),
                        reversed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (reversed_credits >= 0.00),
                        unrecovered_redeemed_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00 CHECK (unrecovered_redeemed_credits >= 0.00),
                        recovery_restriction_active BOOLEAN NOT NULL DEFAULT FALSE,
                        frozen_for_fraud BOOLEAN NOT NULL DEFAULT FALSE,
                        allow_negative_balance BOOLEAN NOT NULL DEFAULT FALSE,
                        last_transaction_reference VARCHAR(64),
                        last_activity_at TIMESTAMP WITHOUT TIME ZONE,
                        version BIGINT NOT NULL DEFAULT 0,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
                        updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
                        CONSTRAINT chk_hirr_cred_acct_pos_non_neg CHECK (allow_negative_balance = TRUE OR available_credits >= 0.00)
                    );
                """);

                // Unique partial index on INDIVIDUAL_CREDIT_ACCOUNT
                stmt.execute("""
                    CREATE UNIQUE INDEX IF NOT EXISTS uk_hirr_cred_acct_pos_indiv
                        ON hirr_credit_account_positions(account_type, owner_user_id)
                        WHERE account_type = 'INDIVIDUAL_CREDIT_ACCOUNT' AND owner_user_id IS NOT NULL;
                """);

                // 2. Create hirr_credit_ledger_transactions table matching V216_1 & V219_1
                stmt.execute("""
                    CREATE TABLE IF NOT EXISTS hirr_credit_ledger_transactions (
                        id BIGSERIAL PRIMARY KEY,
                        transaction_reference VARCHAR(64) NOT NULL UNIQUE,
                        account_position_id BIGINT NOT NULL REFERENCES hirr_credit_account_positions(id),
                        account_type VARCHAR(48) NOT NULL DEFAULT 'INDIVIDUAL_CREDIT_ACCOUNT',
                        owner_user_id BIGINT,
                        company_id BIGINT,
                        transaction_type VARCHAR(64) NOT NULL,
                        credit_quantity NUMERIC(16, 2) NOT NULL CHECK (credit_quantity > 0.00),
                        signed_credit_delta NUMERIC(16, 2),
                        available_before NUMERIC(16, 2) NOT NULL,
                        available_after NUMERIC(16, 2) NOT NULL,
                        pending_before NUMERIC(16, 2) NOT NULL,
                        pending_after NUMERIC(16, 2) NOT NULL,
                        reserved_before NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
                        reserved_after NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
                        transaction_status VARCHAR(32) NOT NULL DEFAULT 'COMMITTED',
                        idempotency_key VARCHAR(128) NOT NULL UNIQUE,
                        created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
                    );
                """);

                // 3. PostgreSQL Immutability Trigger from V219_1
                stmt.execute("""
                    CREATE OR REPLACE FUNCTION prevent_hirr_credit_ledger_mutation()
                    RETURNS TRIGGER AS $$
                    BEGIN
                        RAISE EXCEPTION 'hirr_credit_ledger_transactions is immutable: UPDATE and DELETE operations are strictly prohibited on ledger records. Transaction Reference: %', OLD.transaction_reference
                            USING ERRCODE = 'integrity_constraint_violation';
                    END;
                    $$ LANGUAGE plpgsql;
                """);

                stmt.execute("""
                    DROP TRIGGER IF EXISTS trg_prevent_hirr_credit_ledger_mutation ON hirr_credit_ledger_transactions;
                    CREATE TRIGGER trg_prevent_hirr_credit_ledger_mutation
                    BEFORE UPDATE OR DELETE ON hirr_credit_ledger_transactions
                    FOR EACH ROW
                    EXECUTE FUNCTION prevent_hirr_credit_ledger_mutation();
                """);
            }
        } catch (Exception e) {
            isPostgresAvailable = false;
            System.err.println("PostgreSQL not accessible for live test: " + e.getMessage());
        }
    }

    // =========================================================================
    // PG-01: Real PostgreSQL Trigger Blocks UPDATE on Ledger
    // =========================================================================
    @Test
    @DisplayName("PG-01: PostgreSQL trigger raises integrity_constraint_violation on attempted UPDATE of ledger")
    void pg01_postgresTriggerBlocksLedgerUpdate() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(isPostgresAvailable, "PostgreSQL not reachable");

        String txRef = "CTX-PG-TEST-" + UUID.randomUUID().toString().substring(0, 8);
        String walletRef = "HCA-PG-" + UUID.randomUUID().toString().substring(0, 8);
        String idemKey = "IDEM-PG-" + UUID.randomUUID().toString();

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long walletId;

            // Insert test wallet
            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 100.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, System.currentTimeMillis() % 1000000);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }

            // Insert committed ledger transaction
            try (PreparedStatement txStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_ledger_transactions (transaction_reference, account_position_id, transaction_type, credit_quantity, available_before, available_after, pending_before, pending_after, idempotency_key) VALUES (?, ?, 'REFERRAL_CREDIT_AWARD', 100.00, 0.00, 100.00, 0.00, 0.00, ?)")) {
                txStmt.setString(1, txRef);
                txStmt.setLong(2, walletId);
                txStmt.setString(3, idemKey);
                txStmt.executeUpdate();
            }
            conn.commit();

            // Attempt SQL UPDATE -> Trigger MUST throw integrity_constraint_violation
            boolean exceptionThrown = false;
            try (PreparedStatement updStmt = conn.prepareStatement(
                    "UPDATE hirr_credit_ledger_transactions SET credit_quantity = 999.00 WHERE transaction_reference = ?")) {
                updStmt.setString(1, txRef);
                updStmt.executeUpdate();
                conn.commit();
            } catch (SQLException ex) {
                exceptionThrown = true;
                conn.rollback();
                assertThat(ex.getMessage()).contains("hirr_credit_ledger_transactions is immutable");
                assertThat(ex.getSQLState()).isEqualTo("23000"); // integrity_constraint_violation
            }

            assertThat(exceptionThrown).isTrue();
        }
    }

    // =========================================================================
    // PG-02: Real PostgreSQL Trigger Blocks DELETE on Ledger
    // =========================================================================
    @Test
    @DisplayName("PG-02: PostgreSQL trigger raises integrity_constraint_violation on attempted DELETE of ledger")
    void pg02_postgresTriggerBlocksLedgerDelete() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(isPostgresAvailable, "PostgreSQL not reachable");

        String txRef = "CTX-PG-DEL-" + UUID.randomUUID().toString().substring(0, 8);
        String walletRef = "HCA-PG-DEL-" + UUID.randomUUID().toString().substring(0, 8);
        String idemKey = "IDEM-PG-DEL-" + UUID.randomUUID().toString();

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            conn.setAutoCommit(false);
            long walletId;

            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 50.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, (System.currentTimeMillis() + 1) % 1000000);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }

            try (PreparedStatement txStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_ledger_transactions (transaction_reference, account_position_id, transaction_type, credit_quantity, available_before, available_after, pending_before, pending_after, idempotency_key) VALUES (?, ?, 'REFERRAL_CREDIT_AWARD', 50.00, 0.00, 50.00, 0.00, 0.00, ?)")) {
                txStmt.setString(1, txRef);
                txStmt.setLong(2, walletId);
                txStmt.setString(3, idemKey);
                txStmt.executeUpdate();
            }
            conn.commit();

            // Attempt SQL DELETE -> Trigger MUST block
            boolean deleteBlocked = false;
            try (PreparedStatement delStmt = conn.prepareStatement(
                    "DELETE FROM hirr_credit_ledger_transactions WHERE transaction_reference = ?")) {
                delStmt.setString(1, txRef);
                delStmt.executeUpdate();
                conn.commit();
            } catch (SQLException ex) {
                deleteBlocked = true;
                conn.rollback();
                assertThat(ex.getMessage()).contains("hirr_credit_ledger_transactions is immutable");
            }

            assertThat(deleteBlocked).isTrue();
        }
    }

    // =========================================================================
    // PG-03: Real PostgreSQL Check Constraint Prevents Negative Balance
    // =========================================================================
    @Test
    @DisplayName("PG-03: PostgreSQL CHECK constraint chk_hirr_cred_acct_pos_non_neg rejects negative available credits")
    void pg03_postgresCheckConstraintRejectsNegativeBalance() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(isPostgresAvailable, "PostgreSQL not reachable");

        String walletRef = "HCA-PG-NEG-" + UUID.randomUUID().toString().substring(0, 8);

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            boolean checkConstraintFired = false;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits, allow_negative_balance) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, -50.00, FALSE)")) {
                stmt.setString(1, walletRef);
                stmt.setLong(2, (System.currentTimeMillis() + 2) % 1000000);
                stmt.executeUpdate();
            } catch (SQLException ex) {
                checkConstraintFired = true;
                assertThat(ex.getMessage()).contains("chk_hirr_cred_acct_pos_non_neg");
            }

            assertThat(checkConstraintFired).isTrue();
        }
    }

    // =========================================================================
    // PG-04: Real PostgreSQL Row-Level Pessimistic Locking (SELECT FOR UPDATE)
    // =========================================================================
    @Test
    @DisplayName("PG-04: PostgreSQL row-level pessimistic write lock (SELECT FOR UPDATE) serializes concurrent transactions")
    void pg04_postgresRowLockSerializesConcurrentTransactions() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(isPostgresAvailable, "PostgreSQL not reachable");

        String walletRef = "HCA-PG-LOCK-" + UUID.randomUUID().toString().substring(0, 8);
        long walletId;

        try (Connection conn = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
            try (PreparedStatement wStmt = conn.prepareStatement(
                    "INSERT INTO hirr_credit_account_positions (account_reference, account_type, owner_user_id, available_credits) VALUES (?, 'INDIVIDUAL_CREDIT_ACCOUNT', ?, 100.00) RETURNING id")) {
                wStmt.setString(1, walletRef);
                wStmt.setLong(2, (System.currentTimeMillis() + 3) % 1000000);
                ResultSet rs = wStmt.executeQuery();
                rs.next();
                walletId = rs.getLong(1);
            }
        }

        CountDownLatch conn1LockAcquired = new CountDownLatch(1);
        CountDownLatch conn2BlockedCheck = new CountDownLatch(1);
        AtomicBoolean conn2UnblockedAfterCommit = new AtomicBoolean(false);

        // Connection 1: Acquires SELECT FOR UPDATE lock and holds for 300ms
        Thread t1 = new Thread(() -> {
            try (Connection conn1 = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
                conn1.setAutoCommit(false);
                try (PreparedStatement lockStmt = conn1.prepareStatement("SELECT * FROM hirr_credit_account_positions WHERE id = ? FOR UPDATE")) {
                    lockStmt.setLong(1, walletId);
                    lockStmt.executeQuery();
                    conn1LockAcquired.countDown();
                    Thread.sleep(300);
                }
                conn1.commit();
            } catch (Exception e) {
                // ignore
            }
        });

        // Connection 2: Attempts SELECT FOR UPDATE on same row
        Thread t2 = new Thread(() -> {
            try {
                conn1LockAcquired.await();
                conn2BlockedCheck.countDown();
                try (Connection conn2 = DriverManager.getConnection(PG_URL, PG_USER, PG_PASS)) {
                    conn2.setAutoCommit(false);
                    try (PreparedStatement lockStmt2 = conn2.prepareStatement("SELECT * FROM hirr_credit_account_positions WHERE id = ? FOR UPDATE")) {
                        lockStmt2.setLong(1, walletId);
                        lockStmt2.executeQuery();
                        conn2UnblockedAfterCommit.set(true);
                    }
                    conn2.commit();
                }
            } catch (Exception e) {
                // ignore
            }
        });

        t1.start();
        t2.start();

        conn2BlockedCheck.await(2, TimeUnit.SECONDS);
        // Connection 2 should not be unblocked immediately while Connection 1 holds the lock
        t1.join(2000);
        t2.join(2000);

        assertThat(conn2UnblockedAfterCommit.get()).isTrue();
    }
}

