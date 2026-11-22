package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SupportTicketAuditPostgresIntegrationTest {
    private JdbcTemplate jdbc;
    private boolean postgresAvailable;

    @BeforeAll
    void initializeIsolatedPostgres() {
        postgresAvailable = PostgresTestEnvironment.isAvailable();
        if (!postgresAvailable) return;

        jdbc = PostgresTestEnvironment.getJdbcTemplate();
        PostgresTestEnvironment.ensureBaseSchema();
        PostgresTestEnvironment.applyMigrationScripts("db/manual/V296_10__enforce_support_ticket_audit_append_only.sql");
    }

    @BeforeEach
    void requireIsolatedPostgres() {
        PostgresTestEnvironment.checkAvailability();
        assumeTrue(postgresAvailable, PostgresTestEnvironment.getSkipReason());
    }

    @Test
    void auditRowsCanBeInsertedButCannotBeUpdatedDeletedOrTruncated() {
        String auditId = UUID.randomUUID().toString();
        String reference = "AUDIT-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO support_ticket_audits (audit_id, public_reference, actor_user_id, actor_email, action, outcome, timestamp) " +
                        "VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                auditId, reference, 1L, "audit-test@example.invalid", "ACCESS", "DENIED");

        assertThrows(DataAccessException.class, () -> jdbc.update(
                "UPDATE support_ticket_audits SET outcome = 'ALLOWED' WHERE audit_id = ?", auditId));
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "DELETE FROM support_ticket_audits WHERE audit_id = ?", auditId));
        assertThrows(DataAccessException.class, () -> jdbc.execute("TRUNCATE TABLE support_ticket_audits"));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM support_ticket_audits WHERE audit_id = ?", Integer.class, auditId));
    }
}
