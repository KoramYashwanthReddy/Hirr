package com.hyrrapp.common.iam.jml;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JmlLifecyclePostgresIntegrationTest {

    @Test
    void enforcesJmlConstraintsIdempotencyUniqueTasksAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_jml_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_29__iam_jml_lifecycle_module_46.sql"));

                // Self-approval constraint -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_jml_cases
                        (case_type, principal_id, requester_id, tenant_id, scope_type, identity_category,
                         status, effective_at, approved_by, justification)
                        VALUES ('JOINER', 1, 2, 42, 'COMPANY', 'RECRUITER', 'APPROVED',
                                '2026-12-02T12:00:00Z', 1, 'Self approve')
                        """)).getSQLState());

                // Valid case
                statement.execute("""
                        INSERT INTO iam_jml_cases
                        (case_type, principal_id, requester_id, tenant_id, scope_type, identity_category,
                         status, effective_at, justification, idempotency_key)
                        VALUES ('JOINER', 1, 2, 42, 'COMPANY', 'RECRUITER', 'PENDING_APPROVAL',
                                '2026-12-02T12:00:00Z', 'Onboard', 'idem-jml-1')
                        """);

                // Duplicate idempotency key -> 23505
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_jml_cases
                        (case_type, principal_id, requester_id, tenant_id, scope_type, identity_category,
                         status, effective_at, justification, idempotency_key)
                        VALUES ('JOINER', 1, 2, 42, 'COMPANY', 'RECRUITER', 'PENDING_APPROVAL',
                                '2026-12-02T12:00:00Z', 'Dup', 'idem-jml-1')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_jml_execution_history
                        (case_id, principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 1, 42, 'JML_CASE_CREATED', 'PENDING_APPROVAL', 'tester', 'Created')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_jml_execution_history SET details = 'tampered'",
                        "DELETE FROM iam_jml_execution_history",
                        "TRUNCATE iam_jml_execution_history"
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
