package com.hyrrapp.common.iam.temporal;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TemporalAccessPostgresIntegrationTest {

    @Test
    void enforcesDurationConstraintsIdempotencyAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_temporal_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("CREATE TABLE iam_access_requests (id BIGINT PRIMARY KEY);");
                statement.execute("CREATE TABLE iam_role_assignments (id BIGINT PRIMARY KEY);");
                statement.execute("CREATE TABLE iam_direct_permission_grants (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_26__iam_temporal_access_module_43.sql"));

                // Valid STANDARD (7 days)
                statement.execute("""
                        INSERT INTO iam_temporal_access_requests
                        (principal_id, requester_id, tenant_id, scope_type, target_type, canonical_identifier,
                         access_tier, status, effective_from, expires_at, justification, idempotency_key)
                        VALUES (1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:RECRUITER',
                                'STANDARD', 'PENDING_APPROVAL',
                                '2026-12-02T00:00:00Z', '2026-12-09T00:00:00Z', 'Valid 7d window', 'idem-pg-1')
                        """);

                // Over-limit STANDARD (7 days + 1 second) -> 23514 check_violation
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_temporal_access_requests
                        (principal_id, requester_id, tenant_id, scope_type, target_type, canonical_identifier,
                         access_tier, status, effective_from, expires_at, justification)
                        VALUES (1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:RECRUITER',
                                'STANDARD', 'PENDING_APPROVAL',
                                '2026-12-02T00:00:00Z', '2026-12-09T00:00:01Z', 'Over 7d')
                        """)).getSQLState());

                // Over-limit BREAK_GLASS (61 minutes) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_temporal_access_requests
                        (principal_id, requester_id, tenant_id, scope_type, target_type, canonical_identifier,
                         access_tier, status, effective_from, expires_at, justification)
                        VALUES (1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:ADMIN',
                                'BREAK_GLASS', 'PENDING_APPROVAL',
                                '2026-12-02T00:00:00Z', '2026-12-02T01:01:00Z', 'Over 60m')
                        """)).getSQLState());

                // Duplicate idempotency_key -> 23505 unique_violation
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_temporal_access_requests
                        (principal_id, requester_id, tenant_id, scope_type, target_type, canonical_identifier,
                         access_tier, status, effective_from, expires_at, justification, idempotency_key)
                        VALUES (1, 2, 42, 'COMPANY', 'ROLE', 'COMPANY:RECRUITER',
                                'STANDARD', 'PENDING_APPROVAL',
                                '2026-12-02T00:00:00Z', '2026-12-03T00:00:00Z', 'Dup key', 'idem-pg-1')
                        """)).getSQLState());

                // Append-only history trigger -> 42501
                statement.execute("""
                        INSERT INTO iam_temporal_access_history
                        (temporal_access_id, principal_id, tenant_id, event_type, new_status, actor_username, details, security_revision)
                        VALUES (1, 1, 42, 'REQUEST_CREATED', 'PENDING_APPROVAL', 'tester', 'Created', 0)
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_temporal_access_history SET details = 'tampered'",
                        "DELETE FROM iam_temporal_access_history",
                        "TRUNCATE iam_temporal_access_history"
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
