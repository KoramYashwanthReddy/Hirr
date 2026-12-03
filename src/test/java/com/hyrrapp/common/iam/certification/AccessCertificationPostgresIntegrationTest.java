package com.hyrrapp.common.iam.certification;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccessCertificationPostgresIntegrationTest {

    @Test
    void enforcesCertificationConstraintsNoSelfCertificationAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_cert_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_30__iam_access_certification_module_47.sql"));

                // Valid campaign
                statement.execute("""
                        INSERT INTO iam_certification_campaigns
                        (campaign_code, title, campaign_type, scope_type, tenant_id, status, scheduled_start_at, due_at, created_by, idempotency_key)
                        VALUES ('CERT-1', 'Q4', 'PERIODIC', 'COMPANY', 42, 'ACTIVE',
                                '2026-12-02T00:00:00Z', '2026-12-09T00:00:00Z', 2, 'idem-cert-1')
                        """);

                // Self-certification item (reviewer_id == principal_id) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_certification_items
                        (campaign_id, principal_id, reviewer_id, tenant_id, item_type, canonical_identifier, snapshot_digest, snapshot_captured_at)
                        VALUES (1, 1, 1, 42, 'ROLE_ASSIGNMENT', 'COMPANY:ADMIN', 'd1', '2026-12-02T00:00:00Z')
                        """)).getSQLState());

                // Duplicate idempotency key -> 23505
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_certification_campaigns
                        (campaign_code, title, campaign_type, scope_type, tenant_id, status, scheduled_start_at, due_at, created_by, idempotency_key)
                        VALUES ('CERT-2', 'Q4 Dup', 'PERIODIC', 'COMPANY', 42, 'ACTIVE',
                                '2026-12-02T00:00:00Z', '2026-12-09T00:00:00Z', 2, 'idem-cert-1')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_certification_history
                        (campaign_id, principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 1, 42, 'CAMPAIGN_CREATED', 'DRAFT', 'tester', 'Created')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_certification_history SET details = 'tampered'",
                        "DELETE FROM iam_certification_history",
                        "TRUNCATE iam_certification_history"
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
