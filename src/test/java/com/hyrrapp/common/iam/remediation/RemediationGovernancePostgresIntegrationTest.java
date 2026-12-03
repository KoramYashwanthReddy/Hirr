package com.hyrrapp.common.iam.remediation;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RemediationGovernancePostgresIntegrationTest {

    @Test
    void enforcesSeparationConstraintsExceptionValidityAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_rem_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_33__iam_remediation_exceptions_module_50.sql"));

                // Self-approved remediation case -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_remediation_cases
                        (case_code, source_type, principal_id, tenant_id, scope_type, target_type,
                         canonical_identifier, severity, plan_approved_by, due_at)
                        VALUES ('REM-SELF', 'MANUAL', 1, 42, 'COMPANY', 'ROLE_ASSIGNMENT',
                                'COMPANY:ADMIN', 'HIGH', 1, '2026-12-10T00:00:00Z')
                        """)).getSQLState());

                // Self-approved exception (requester == approved_by) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_governance_exceptions
                        (exception_code, policy_reference, principal_id, tenant_id, scope_type, target_type,
                         canonical_identifier, resource_scope, requester_id, business_justification,
                         compensating_control, evidence_reference, risk_level, approved_by, effective_from, expires_at)
                        VALUES ('EXC-SELF', 'POL-1', 2, 42, 'COMPANY', 'ROLE_ASSIGNMENT',
                                'COMPANY:ADMIN', 'GLOBAL', 1, 'Need', 'MFA', 'evd://1', 'HIGH', 1,
                                '2026-12-02T00:00:00Z', '2026-12-09T00:00:00Z')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_remediation_history
                        (principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 42, 'CASE_CREATED', 'OPEN', 'sec', 'Opened')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_remediation_history SET details = 'tampered'",
                        "DELETE FROM iam_remediation_history",
                        "TRUNCATE iam_remediation_history"
                }) {
                    assertEquals("42501", assertThrows(SQLException.class, () -> statement.execute(mutation)).getSQLState());
                }
            } finally {
                statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }

    private String resource(String path) throws Exception {
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
