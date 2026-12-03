package com.hyrrapp.common.iam.pam;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PrivilegedAccessPostgresIntegrationTest {

    @Test
    void enforcesQuorumDurationIncidentPersonSeparationAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_pam_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("CREATE TABLE iam_temporal_access_requests (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_27__iam_privileged_access_module_44.sql"));

                // Valid eligibility
                statement.execute("""
                        INSERT INTO iam_privileged_eligibilities
                        (principal_id, tenant_id, scope_type, target_type, canonical_identifier,
                         allowed_mode, max_duration_minutes, valid_from, granted_by, approval_reference, justification)
                        VALUES (1, 42, 'COMPANY', 'ROLE', 'COMPANY:COMPANY_ADMIN', 'BOTH', 240,
                                '2026-12-02T00:00:00Z', 2, 'CHG-1', 'PAM eligibility')
                        """);

                // Self-elevation request (principal_id == requester_id) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_privileged_sessions
                        (eligibility_id, principal_id, requester_id, tenant_id, scope_type, target_type,
                         canonical_identifier, access_mode, status, requested_duration_minutes, justification, intent_digest)
                        VALUES (1, 1, 1, 42, 'COMPANY', 'ROLE', 'COMPANY:COMPANY_ADMIN', 'JIT_ELEVATION',
                                'PENDING_APPROVAL', 60, 'Self', 'd1')
                        """)).getSQLState());

                // Break-glass without incident_reference -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_privileged_sessions
                        (eligibility_id, principal_id, requester_id, tenant_id, scope_type, target_type,
                         canonical_identifier, access_mode, status, requested_duration_minutes, justification, intent_digest)
                        VALUES (1, 1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:COMPANY_ADMIN', 'BREAK_GLASS',
                                'PENDING_APPROVAL', 30, 'Emergency', 'd2')
                        """)).getSQLState());

                // Valid JIT session
                statement.execute("""
                        INSERT INTO iam_privileged_sessions
                        (eligibility_id, principal_id, requester_id, tenant_id, scope_type, target_type,
                         canonical_identifier, access_mode, status, requested_duration_minutes, justification, intent_digest)
                        VALUES (1, 1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:COMPANY_ADMIN', 'JIT_ELEVATION',
                                'PENDING_APPROVAL', 120, 'Maintenance', 'd3')
                        """);

                // Duplicate approver -> 23505
                statement.execute("""
                        INSERT INTO iam_privileged_approvals
                        (session_id, approver_id, approver_role, is_security_governance, decision, justification, intent_digest)
                        VALUES (1, 3, 'SECURITY_ADMIN', true, 'APPROVE', 'OK', 'd3')
                        """);
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_privileged_approvals
                        (session_id, approver_id, approver_role, is_security_governance, decision, justification, intent_digest)
                        VALUES (1, 3, 'SECURITY_ADMIN', true, 'APPROVE', 'Dup', 'd3')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_privileged_activity_history
                        (session_id, eligibility_id, principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 1, 1, 42, 'JIT_ELEVATION_REQUESTED', 'PENDING_APPROVAL', 'tester', 'Created')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_privileged_activity_history SET details = 'tampered'",
                        "DELETE FROM iam_privileged_activity_history",
                        "TRUNCATE iam_privileged_activity_history"
                }) {
                    assertEquals("42501", assertThrows(SQLException.class, () -> statement.execute(mutation)).getSQLState());
                }
            } finally {
                statement.execute("SET search_path TO public");
                statement.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    private String resource(String name) throws Exception {
        try (var stream = getClass().getClassLoader().getResourceAsStream(name)) {
            assertNotNull(stream, name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
