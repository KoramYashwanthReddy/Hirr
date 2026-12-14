package com.hyrrapp.modules.velocity;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the runtime Flyway SQL against an isolated real PostgreSQL schema. */
class ReferralVelocityPostgresIntegrationTest {

    @Test
    void installsVelocityTablesAndSeedPoliciesIdempotently() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String schema = "velocity_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            try {
                statement.execute("SET search_path TO " + schema);
                statement.execute("CREATE TABLE companies (id BIGINT PRIMARY KEY)");
                ClassPathResource migration = new ClassPathResource(
                        "db/migration/V1_51__install_referral_velocity_tables.sql");
                ScriptUtils.executeSqlScript(connection, migration);
                ScriptUtils.executeSqlScript(connection, migration);

                try (ResultSet rows = statement.executeQuery(
                        "SELECT COUNT(*) FROM referral_velocity_policies")) {
                    assertTrue(rows.next());
                    assertEquals(6, rows.getLong(1));
                }
                try (ResultSet rows = statement.executeQuery(
                        "SELECT COUNT(*) FROM pg_indexes WHERE schemaname = '" + schema
                                + "' AND indexname = 'idx_ref_vel_enf_company_actor'")) {
                    assertTrue(rows.next());
                    assertEquals(1, rows.getLong(1));
                }
                statement.execute("INSERT INTO companies (id) VALUES (42)");
                statement.execute("INSERT INTO referral_velocity_enforcements "
                        + "(enforcement_reference, company_id, activity_type, actor_id, rate_limit_key, action, blocked_until) "
                        + "VALUES ('test-enforcement', 42, 'REFERRAL_SUBMISSION', 'actor-1', 'key-1', "
                        + "'TEMPORARILY_BLOCK', CURRENT_TIMESTAMP + INTERVAL '1 hour')");
            } finally {
                statement.execute("SET search_path TO public");
                statement.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
