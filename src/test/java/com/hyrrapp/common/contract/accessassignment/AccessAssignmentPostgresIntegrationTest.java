package com.hyrrapp.common.contract.accessassignment;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccessAssignmentPostgresIntegrationTest {
    @Test
    void nullScopedDuplicatesOrphansAndAuditMutationAreRejected() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "iam_integrity_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection()) {
            try (var statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA " + schema);
                statement.execute("SET search_path TO " + schema);
                try {
                    statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY)");
                    statement.execute("INSERT INTO users VALUES (1); INSERT INTO companies VALUES (42)");
                    statement.execute(resource("db/migration/V1_9__iam_access_assignments_module_22.sql"));
                    statement.execute(resource("db/migration/V1_10__iam_assignment_integrity.sql"));
                    statement.execute(resource("db/migration/V1_11__iam_assignment_expiration.sql"));
                    statement.execute(resource("db/migration/V1_12__iam_assignment_lifecycle_invalidation.sql"));
                    String insert = "INSERT INTO iam_role_assignments (principal_id,canonical_role,scope_type,source,status,assigned_by,justification,effective_at) "
                            + "VALUES (1,'CORE_SYSTEM:USER','PLATFORM','ADMINISTRATIVE','ACTIVE','test','test',CURRENT_TIMESTAMP)";
                    statement.execute(insert);
                    assertEquals("23505", assertThrows(SQLException.class, () -> statement.execute(insert)).getSQLState());
                    statement.execute("UPDATE iam_role_assignments SET status='REVOKED'");
                    assertDoesNotThrow(() -> statement.execute(insert));
                    assertEquals("23503", assertThrows(SQLException.class,
                            () -> statement.execute(insert.replace("VALUES (1,", "VALUES (999,"))).getSQLState());
                    assertEquals("23514", assertThrows(SQLException.class,
                            () -> statement.execute("UPDATE iam_role_assignments SET security_revision=-1")).getSQLState());
                    statement.execute("INSERT INTO iam_access_assignment_audit (target_type,target_id,principal_id,action,actor,details,created_at) "
                            + "VALUES ('ROLE',1,1,'CREATE','test','test',CURRENT_TIMESTAMP)");
                    for (String mutation : new String[]{"UPDATE iam_access_assignment_audit SET action='REVOKE'",
                            "DELETE FROM iam_access_assignment_audit", "TRUNCATE iam_access_assignment_audit"}) {
                        assertEquals("42501", assertThrows(SQLException.class, () -> statement.execute(mutation)).getSQLState());
                    }
                } finally {
                    statement.execute("SET search_path TO public");
                    statement.execute("DROP SCHEMA " + schema + " CASCADE");
                }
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
