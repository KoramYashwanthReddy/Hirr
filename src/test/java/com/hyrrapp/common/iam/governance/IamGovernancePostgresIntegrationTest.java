package com.hyrrapp.common.iam.governance;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IamGovernancePostgresIntegrationTest {

    @Test
    void enforcesPolicyChangeConstraintsAndAppendOnlyAuditHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_m55_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3);");
                statement.execute(resource("db/migration/V1_38__iam_enterprise_governance_hub_module_55.sql"));

                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_m55_policy_change_requests
                        (request_code, scope_type, request_kind, policy_key, target_version,
                         conditions_json, impact_summary, justification, requester_id, approver_id, correlation_id)
                        VALUES ('M55-SELF-APP', 'PLATFORM', 'POLICY_UPDATE', 'HIR_IAM_BASELINE_POLICY', 'V1.1.0',
                                '{}', 'Impact', 'Just', 1, 1, 'corr-1')
                        """)).getSQLState());

                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_m55_policy_change_requests
                        (request_code, scope_type, request_kind, policy_key, target_version,
                         conditions_json, impact_summary, justification, requester_id, approver_id, executor_id, correlation_id)
                        VALUES ('M55-SELF-EXEC', 'PLATFORM', 'POLICY_PUBLISH', 'HIR_IAM_BASELINE_POLICY', 'V1.1.0',
                                '{}', 'Impact', 'Just', 1, 2, 2, 'corr-2')
                        """)).getSQLState());

                statement.execute("""
                        INSERT INTO iam_m55_audit_history
                        (event_code, actor_id, actor_role, action_type, target_type,
                         target_id, outcome, reason, correlation_id)
                        VALUES ('EVT-M55-1', 1, 'SYSTEM_ADMIN', 'POLICY_REQUEST_SUBMITTED', 'POLICY_REQUEST',
                                'M55-1', 'SUCCESS', 'Initial', 'corr-3')
                        """);
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("UPDATE iam_m55_audit_history SET outcome = 'FAILED' WHERE event_code = 'EVT-M55-1'")
                ).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("DELETE FROM iam_m55_audit_history WHERE event_code = 'EVT-M55-1'")
                ).getSQLState());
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
