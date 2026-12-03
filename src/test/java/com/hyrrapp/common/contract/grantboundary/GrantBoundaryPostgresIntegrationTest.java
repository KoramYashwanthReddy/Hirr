package com.hyrrapp.common.contract.grantboundary;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GrantBoundaryPostgresIntegrationTest {
    @Test
    void migrationEnforcesTenantWindowAndForeignKeys() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "grant_boundary_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA " + schema);
                statement.execute("SET LOCAL search_path TO " + schema);
                statement.execute("CREATE TABLE users (id BIGINT PRIMARY KEY); CREATE TABLE companies (id BIGINT PRIMARY KEY)");
                statement.execute("INSERT INTO users VALUES (1),(2); INSERT INTO companies VALUES (3)");
                try (var stream = getClass().getClassLoader().getResourceAsStream("db/migration/V1_21__iam_grant_boundaries.sql")) {
                    assertNotNull(stream);
                    statement.execute(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
                }
                String base = "INSERT INTO iam_grant_boundaries(actor_id,target_id,tenant_id,scope_type,operation,canonical_identifier,status,valid_from,valid_until,approval_reference) VALUES ";
                statement.execute(base + "(1,2,3,'COMPANY','ASSIGN_ROLE','COMPANY:RECRUITER','DRAFT',now(),now()+interval '1 hour','fixture')");
                var savepoint = connection.setSavepoint();
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute(base + "(1,2,NULL,'COMPANY','ASSIGN_ROLE','COMPANY:RECRUITER','DRAFT',now(),now()+interval '1 hour','fixture')")).getSQLState());
                connection.rollback(savepoint);
                savepoint = connection.setSavepoint();
                assertEquals("23514", assertThrows(SQLException.class, () -> statement.execute(base + "(1,2,3,'COMPANY','ASSIGN_ROLE','COMPANY:RECRUITER','DRAFT',now(),now(),'fixture')")).getSQLState());
                connection.rollback(savepoint);
                savepoint = connection.setSavepoint();
                assertEquals("23503", assertThrows(SQLException.class, () -> statement.execute(base + "(1,999,3,'COMPANY','ASSIGN_ROLE','COMPANY:RECRUITER','DRAFT',now(),now()+interval '1 hour','fixture')")).getSQLState());
                connection.rollback(savepoint);
            } finally {
                connection.rollback();
            }
        }
    }
}
