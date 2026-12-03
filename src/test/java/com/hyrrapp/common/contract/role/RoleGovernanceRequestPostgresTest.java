package com.hyrrapp.common.contract.role;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class RoleGovernanceRequestPostgresTest {
    @Test void requestsCannotExceedAuthorityWindowOrReferenceUnknownPrincipals() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "role_request_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = PostgresTestEnvironment.getDataSource().getConnection(); var sql = connection.createStatement()) {
            sql.execute("CREATE SCHEMA " + schema);
            sql.execute("SET search_path TO " + schema);
            try {
                sql.execute("CREATE TABLE users(id BIGINT PRIMARY KEY); CREATE TABLE companies(id BIGINT PRIMARY KEY); INSERT INTO users VALUES (1)");
                try (var in = getClass().getClassLoader().getResourceAsStream("db/migration/V1_17__role_registry_governance_requests.sql")) {
                    assertNotNull(in);
                    sql.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
                String insert = "INSERT INTO iam_role_registry_governance_requests(requester_id,operation_scope,reason,correlation_id,requested_at,requested_expires_at) VALUES (1,'CREATE_DRAFT','test','test',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP + INTERVAL '1 hour')";
                sql.execute(insert);
                assertEquals("23514", assertThrows(SQLException.class, () -> sql.execute(insert.replace("1 hour", "25 hours"))).getSQLState());
                assertEquals("23503", assertThrows(SQLException.class, () -> sql.execute(insert.replace("VALUES (1,", "VALUES (999,"))).getSQLState());
            } finally {
                sql.execute("SET search_path TO public");
                sql.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
