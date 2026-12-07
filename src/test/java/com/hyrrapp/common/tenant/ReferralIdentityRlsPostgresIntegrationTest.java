package com.hyrrapp.common.tenant;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReferralIdentityRlsPostgresIntegrationTest {

    @Test
    void migrationDeniesAbsentAndCrossTenantContextOnReadsAndWrites() throws Exception {
        PostgresTestEnvironment.checkAvailability();
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String schema = "rls_probe_" + suffix;
        String role = "rls_reader_" + suffix;
        String migration;
        try (var stream = new ClassPathResource(
                "db/migration/V1_49__fail_closed_referral_identity_tenant_policies.sql").getInputStream()) {
            migration = StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
        }

        try (Connection connection = PostgresTestEnvironment.getDataSource().getConnection()) {
            connection.setAutoCommit(false);
            try (Statement sql = connection.createStatement()) {
                sql.execute("CREATE ROLE " + role + " NOLOGIN NOSUPERUSER NOBYPASSRLS");
                sql.execute("CREATE SCHEMA " + schema);
                sql.execute("SET search_path TO " + schema);
                sql.execute("CREATE TABLE referral_identity_evaluations (id bigint PRIMARY KEY, company_id bigint NOT NULL)");
                sql.execute("CREATE TABLE referral_identity_findings (id bigint PRIMARY KEY, company_id bigint NOT NULL)");
                sql.execute("INSERT INTO referral_identity_evaluations VALUES (1, 1), (2, 2)");
                sql.execute("INSERT INTO referral_identity_findings VALUES (1, 1), (2, 2)");
                sql.execute("CREATE POLICY app_tenant_isolation_policy_referral_identity_evaluations "
                        + "ON referral_identity_evaluations USING (current_setting('app.current_company_id', true) IS NULL)");
                sql.execute("GRANT USAGE ON SCHEMA " + schema + " TO " + role);
                sql.execute("GRANT SELECT, INSERT ON referral_identity_evaluations, referral_identity_findings TO " + role);
                sql.execute(migration);
                sql.execute("SET ROLE " + role);

                assertThat(count(sql, "referral_identity_evaluations")).isZero();
                assertThat(count(sql, "referral_identity_findings")).isZero();
                sql.execute("SELECT set_config('hyrrapp.current_tenant_id', '1', true)");
                assertThat(count(sql, "referral_identity_evaluations")).isEqualTo(1);
                assertThat(count(sql, "referral_identity_findings")).isEqualTo(1);
                Savepoint deniedWrite = connection.setSavepoint();
                assertThatThrownBy(() -> sql.execute("INSERT INTO referral_identity_evaluations VALUES (3, 2)"))
                        .isInstanceOf(SQLException.class)
                        .satisfies(error -> assertThat(((SQLException) error).getSQLState()).isEqualTo("42501"));
                connection.rollback(deniedWrite);
                sql.execute("SELECT set_config('hyrrapp.current_tenant_id', '2', true)");
                assertThat(count(sql, "referral_identity_evaluations")).isEqualTo(1);
                assertThat(count(sql, "referral_identity_findings")).isEqualTo(1);
                sql.execute("SELECT set_config('hyrrapp.current_tenant_id', '', true)");
                sql.execute("SELECT set_config('hyrrapp.platform_admin_bypass', 'true', true)");
                assertThat(count(sql, "referral_identity_evaluations")).isEqualTo(2);
                assertThat(count(sql, "referral_identity_findings")).isEqualTo(2);
            } finally {
                connection.rollback();
            }
        }
    }

    private int count(Statement sql, String table) throws SQLException {
        try (ResultSet rows = sql.executeQuery("SELECT count(*) FROM " + table)) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
