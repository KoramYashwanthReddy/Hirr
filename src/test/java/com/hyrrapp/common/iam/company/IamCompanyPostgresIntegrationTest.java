package com.hyrrapp.common.iam.company;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IamCompanyPostgresIntegrationTest {

    @Test
    void enforcesCompanyConstraintsAndAppendOnlyAuditHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_m54_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_37__iam_company_access_governance_module_54.sql"));

                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_m54_company_governance_requests
                        (request_code, tenant_id, request_kind, target_identifier,
                         payload_json, impact_summary, justification, requester_id, approver_id, correlation_id)
                        VALUES ('M54-SELF', 42, 'CUSTOM_ROLE_CREATE', 'ROLE_1',
                                '{}', 'Impact', 'Just', 1, 1, 'corr-1')
                        """)).getSQLState());

                statement.execute("""
                        INSERT INTO iam_m54_audit_history
                        (event_code, tenant_id, actor_id, actor_role, action_type, target_type,
                         target_id, outcome, reason, correlation_id)
                        VALUES ('EVT-M54-1', 42, 1, 'COMPANY_OWNER', 'CUSTOM_ROLE_CREATE_REQUESTED', 'COMPANY_CUSTOM_ROLE',
                                'ROLE_1', 'SUCCESS', 'Initial', 'corr-2')
                        """);
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("UPDATE iam_m54_audit_history SET outcome = 'FAILED' WHERE event_code = 'EVT-M54-1'")
                ).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("DELETE FROM iam_m54_audit_history WHERE event_code = 'EVT-M54-1'")
                ).getSQLState());
            } finally {
                // SQL SET is not tracked by the connection pool; restore before reuse.
                statement.execute("RESET search_path");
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
