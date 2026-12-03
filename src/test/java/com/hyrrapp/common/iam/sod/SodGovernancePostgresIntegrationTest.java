package com.hyrrapp.common.iam.sod;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SodGovernancePostgresIntegrationTest {

    @Test
    void enforcesSodRulesCanonicalPersonUniquenessAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_sod_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3), (4); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_28__iam_sod_and_dual_control_module_45.sql"));

                // Verify seeded sensitive action classifications
                try (var rs = statement.executeQuery("SELECT count(*) FROM iam_sensitive_action_classifications")) {
                    assertTrue(rs.next());
                    assertEquals(6, rs.getInt(1));
                }

                // Self-conflict rule (subject_a == subject_b) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_sod_rules
                        (rule_code, rule_type, subject_a, subject_b, scope_type, tenant_id, policy_version, approval_reference, created_by)
                        VALUES ('SOD-BAD', 'STATIC_ROLE', 'COMPANY:ADMIN', 'company:admin', 'COMPANY', 42, 'V1.0.0', 'CHG-1', 1)
                        """)).getSQLState());

                // Maker == target -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_dual_control_requests
                        (action_code, classification, scope_type, tenant_id, maker_id, maker_person_key,
                         target_principal_id, target_person_key, parameters_json, intent_digest, policy_version,
                         required_approvals, requires_security_governance, status, expires_at)
                        VALUES ('ROLE_CHANGE', 'SENSITIVE', 'COMPANY', 42, 1, 'p1@test', 1, 'p1@test',
                                '{}', 'd1', 'V1.0.0', 2, true, 'PENDING_APPROVAL', '2026-12-03T00:00:00Z')
                        """)).getSQLState());

                // Valid dual-control request
                statement.execute("""
                        INSERT INTO iam_dual_control_requests
                        (action_code, classification, scope_type, tenant_id, maker_id, maker_person_key,
                         target_principal_id, target_person_key, parameters_json, intent_digest, policy_version,
                         required_approvals, requires_security_governance, status, expires_at)
                        VALUES ('ROLE_CHANGE', 'SENSITIVE', 'COMPANY', 42, 1, 'p1@test', 2, 'p2@test',
                                '{}', 'd1', 'V1.0.0', 2, true, 'PENDING_APPROVAL', '2026-12-03T00:00:00Z')
                        """);

                // Duplicate canonical person across two user IDs (3 and 4) -> 23505
                statement.execute("""
                        INSERT INTO iam_dual_control_approvals
                        (request_id, approver_id, canonical_person_key, approver_role, is_security_governance, decision, justification, intent_digest)
                        VALUES (1, 3, 'same-person@test', 'SECURITY_ADMIN', true, 'APPROVE', 'OK', 'd1')
                        """);
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_dual_control_approvals
                        (request_id, approver_id, canonical_person_key, approver_role, is_security_governance, decision, justification, intent_digest)
                        VALUES (1, 4, 'same-person@test', 'ADMIN', false, 'APPROVE', 'Alt account', 'd1')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_sod_governance_history
                        (request_id, principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 2, 42, 'DUAL_CONTROL_REQUESTED', 'PENDING_APPROVAL', 'tester', 'Created')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_sod_governance_history SET details = 'tampered'",
                        "DELETE FROM iam_sod_governance_history",
                        "TRUNCATE iam_sod_governance_history"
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
