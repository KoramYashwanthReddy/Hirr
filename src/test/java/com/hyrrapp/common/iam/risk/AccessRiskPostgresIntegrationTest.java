package com.hyrrapp.common.iam.risk;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccessRiskPostgresIntegrationTest {

    @Test
    void enforcesNoAutoRemediationDeduplicationIndexAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_risk_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_31__iam_access_risk_detection_module_48.sql"));

                // auto_remediation_enabled = TRUE must fail CHECK constraint -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_risk_detection_policies
                        (policy_code, risk_category, severity, scope_type, tenant_id, auto_remediation_enabled, created_by)
                        VALUES ('POL_AUTO', 'EXCESSIVE_PRIVILEGE', 'HIGH', 'COMPANY', 42, TRUE, 1)
                        """)).getSQLState());

                statement.execute("""
                        INSERT INTO iam_access_risk_scans
                        (scan_code, scope_type, tenant_id, triggered_by, scan_mode, status)
                        VALUES ('SCAN-1', 'COMPANY', 42, 1, 'ON_DEMAND', 'COMPLETED')
                        """);

                statement.execute("""
                        INSERT INTO iam_access_risk_findings
                        (scan_id, finding_fingerprint, risk_category, severity, principal_id, tenant_id, target_type,
                         canonical_identifier, telemetry_status, evidence_json, recommended_action, status)
                        VALUES (1, 'fp-dup-1', 'EXPIRED_STALE_AUTHORITY', 'HIGH', 2, 42, 'ROLE_ASSIGNMENT',
                                'COMPANY:RECRUITER', 'SUFFICIENT', '{}', 'Revoke', 'VERIFIED')
                        """);

                // Duplicate open fingerprint -> 23505
                assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_access_risk_findings
                        (scan_id, finding_fingerprint, risk_category, severity, principal_id, tenant_id, target_type,
                         canonical_identifier, telemetry_status, evidence_json, recommended_action, status)
                        VALUES (1, 'fp-dup-1', 'EXPIRED_STALE_AUTHORITY', 'HIGH', 2, 42, 'ROLE_ASSIGNMENT',
                                'COMPANY:RECRUITER', 'SUFFICIENT', '{}', 'Revoke', 'SUSPECTED')
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_access_risk_history
                        (finding_id, scan_id, principal_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 1, 2, 42, 'FINDING_DETECTED', 'VERIFIED', 'sec', 'Detected')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_access_risk_history SET details = 'tampered'",
                        "DELETE FROM iam_access_risk_history",
                        "TRUNCATE iam_access_risk_history"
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
