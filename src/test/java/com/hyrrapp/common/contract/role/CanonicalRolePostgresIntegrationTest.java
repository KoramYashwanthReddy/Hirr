package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CanonicalRolePostgresIntegrationTest {
    @Test void constraintsAndHistoryProtectRoleEvidence() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "role_registry_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection(); var sql = connection.createStatement()) {
            sql.execute("CREATE SCHEMA " + schema);
            sql.execute("SET search_path TO " + schema);
            try {
                sql.execute("CREATE TABLE users(id BIGINT PRIMARY KEY); CREATE TABLE companies(id BIGINT PRIMARY KEY); INSERT INTO users VALUES (1); INSERT INTO companies VALUES (42)");
                try (var stream = getClass().getClassLoader().getResourceAsStream("db/migration/V1_16__canonical_role_registry_module_11.sql")) {
                    assertNotNull(stream);
                    sql.execute(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
                }
                String insert = "INSERT INTO iam_canonical_roles(canonical_id,namespace,role_code,scope_type,classification,owner,provenance,description) VALUES ('CORE_SYSTEM:USER','CORE_SYSTEM','USER','PLATFORM','GENERAL','IAM','test','test')";
                sql.execute(insert);
                assertEquals("23505", assertThrows(SQLException.class, () -> sql.execute(insert)).getSQLState());
                assertEquals("23514", assertThrows(SQLException.class, () -> sql.execute(insert.replace("CORE_SYSTEM:USER", "CORE_SYSTEM:OTHER"))).getSQLState());
                sql.execute("INSERT INTO iam_canonical_role_versions(role_id,revision,snapshot,actor_id,reason) VALUES (1,1,'{}',1,'test')");
                assertEquals("42501", assertThrows(SQLException.class, () -> sql.execute("DELETE FROM iam_canonical_role_versions")).getSQLState());
                assertEquals("23503", assertThrows(SQLException.class, () -> sql.execute("INSERT INTO iam_legacy_role_mappings(role_id,tenant_id,source,legacy_code,provenance) VALUES (1,42,'test','USER','test')")).getSQLState());
                sql.execute("INSERT INTO iam_legacy_role_mappings(role_id,source,legacy_code,provenance) VALUES (1,'test','USER','test')");
                assertEquals("23505", assertThrows(SQLException.class, () -> sql.execute("INSERT INTO iam_legacy_role_mappings(role_id,source,legacy_code,provenance) VALUES (1,'test','USER','test')")).getSQLState());
            } finally {
                sql.execute("SET search_path TO public");
                sql.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
