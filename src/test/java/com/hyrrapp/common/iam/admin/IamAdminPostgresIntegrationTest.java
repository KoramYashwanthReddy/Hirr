package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IamAdminPostgresIntegrationTest {

    @Test
    void enforcesRoleChangeSeparationAndAppendOnlyActivityHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_m51_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2), (3); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_16__canonical_role_registry_module_11.sql"));
                statement.execute(resource("db/migration/V1_34__iam_admin_dashboard_and_role_governance_module_51.sql"));

                // Self-approval blocked by chk_iam_m51_no_self_approve -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_admin_role_change_requests
                        (request_code, request_type, tenant_id, scope_type, namespace, role_code,
                         classification, owner, provenance, description, justification, impact_summary,
                         requester_id, approver_id, correlation_id)
                        VALUES ('RCR-SELF', 'CREATE_ROLE', 42, 'COMPANY', 'COMPANY', 'ANALYST',
                                'COMPANY', 'IAM', 'M51', 'Desc', 'Just', 'Impact', 1, 1, 'corr-1')
                        """)).getSQLState());

                // Self-execution blocked by chk_iam_m51_no_self_execute -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_admin_role_change_requests
                        (request_code, request_type, tenant_id, scope_type, namespace, role_code,
                         classification, owner, provenance, description, justification, impact_summary,
                         requester_id, approver_id, executor_id, correlation_id)
                        VALUES ('RCR-EXEC', 'CREATE_ROLE', 42, 'COMPANY', 'COMPANY', 'ANALYST',
                                'COMPANY', 'IAM', 'M51', 'Desc', 'Just', 'Impact', 1, 2, 2, 'corr-2')
                        """)).getSQLState());

                // Append-only activity history -> 42501 on UPDATE/DELETE
                statement.execute("""
                        INSERT INTO iam_admin_activity_history
                        (event_code, tenant_id, actor_id, actor_role, action_type, target_type,
                         target_id, outcome, reason, correlation_id)
                        VALUES ('EVT-1', 42, 1, 'SYSTEM_ADMIN', 'ROLE_CREATE_REQUESTED', 'CANONICAL_ROLE',
                                'COMPANY:ANALYST', 'SUCCESS', 'Initial', 'corr-3')
                        """);
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("UPDATE iam_admin_activity_history SET outcome = 'FAILED' WHERE event_code = 'EVT-1'")
                ).getSQLState());
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        statement.execute("DELETE FROM iam_admin_activity_history WHERE event_code = 'EVT-1'")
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
