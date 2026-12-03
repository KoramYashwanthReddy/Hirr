package com.hyrrapp.common.iam.compliance;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ComplianceGovernancePostgresIntegrationTest {

    @Test
    void enforcesNoSelfValidationLegalHoldTamperProtectionAndAppendOnlyHistory() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_comp_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("SET search_path TO " + schema);
            try {
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY);");
                statement.execute("INSERT INTO users VALUES (1), (2); INSERT INTO companies VALUES (42);");
                statement.execute(resource("db/migration/V1_32__iam_compliance_governance_module_49.sql"));

                statement.execute("""
                        INSERT INTO iam_compliance_controls
                        (control_code, framework_code, framework_version, requirement_ref, title, description,
                         control_domain, scope_type, tenant_id, owner_id)
                        VALUES ('CTRL-1', 'ISO_27001', '2022', 'A.5.15', 'Access Control', 'Desc', 'IAM', 'COMPANY', 42, 1)
                        """);

                // Self-validation (submitted_by == validated_by) -> 23514
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute("""
                        INSERT INTO iam_compliance_evidence
                        (evidence_code, control_id, tenant_id, collection_mode, source_module, provenance_ref,
                         payload_json, sha256_digest, evidence_status, submitted_by, validated_by)
                        VALUES ('EVD-SELF', 1, 42, 'MANUAL_SUBMISSION', 'MANUAL', 'doc://1', '{}', 'abc', 'VALIDATED', 1, 1)
                        """)).getSQLState());

                // Validated evidence under legal hold
                statement.execute("""
                        INSERT INTO iam_compliance_evidence
                        (evidence_code, control_id, tenant_id, collection_mode, source_module, provenance_ref,
                         payload_json, sha256_digest, evidence_status, submitted_by, validated_by, legal_hold)
                        VALUES ('EVD-HOLD', 1, 42, 'MANUAL_SUBMISSION', 'MANUAL', 'doc://1', '{"ok":true}', 'abc', 'VALIDATED', 1, 2, TRUE)
                        """);

                // Tamper payload on VALIDATED evidence -> 42501
                assertEquals("42501", assertThrows(SQLException.class, () -> statement.execute("""
                        UPDATE iam_compliance_evidence SET payload_json = '{"tampered":true}' WHERE evidence_code = 'EVD-HOLD'
                        """)).getSQLState());

                // Delete evidence under legal hold -> 42501
                assertEquals("42501", assertThrows(SQLException.class, () -> statement.execute("""
                        DELETE FROM iam_compliance_evidence WHERE evidence_code = 'EVD-HOLD'
                        """)).getSQLState());

                // Append-only history -> 42501
                statement.execute("""
                        INSERT INTO iam_compliance_audit_history
                        (control_id, tenant_id, event_type, new_status, actor_username, details)
                        VALUES (1, 42, 'CONTROL_CREATED', 'CONFIGURED', 'comp', 'Mapped')
                        """);
                for (String mutation : new String[]{
                        "UPDATE iam_compliance_audit_history SET details = 'tampered'",
                        "DELETE FROM iam_compliance_audit_history",
                        "TRUNCATE iam_compliance_audit_history"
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
