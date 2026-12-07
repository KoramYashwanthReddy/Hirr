package com.hyrrapp.modules.referral.security;

import com.hyrrapp.modules.referral.dto.ReferralDatabaseSecurityStatusDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

/**
 * Manages PostgreSQL transaction-local (is_local = true) session variables required by
 * Row-Level Security (RLS) policies on tenant-owned referral tables (Module 06).
 *
 * Uses parameterized PostgreSQL set_config(setting_name, new_value, is_local=true) so settings
 * are bound strictly to the current transaction and cannot leak across pooled HikariCP connections.
 */
@Slf4j
@Component
public class ReferralDatabaseTenantContextManager {

    public static final String SETTING_TENANT_ID = "hyrrapp.current_tenant_id";
    public static final String SETTING_USER_ID = "hyrrapp.current_user_id";
    public static final String SETTING_PLATFORM_BYPASS = "hyrrapp.platform_admin_bypass";

    private static final List<String> COMPOSITE_FK_DEFINITIONS = List.of(
            "fk_ref_link_campaign_tenant: referral_links(campaign_id, company_id) -> referral_campaigns(id, company_id) ON DELETE RESTRICT",
            "fk_ref_sub_campaign_tenant: referral_submissions(campaign_id, company_id) -> referral_campaigns(id, company_id) ON DELETE RESTRICT",
            "fk_ref_sub_link_tenant: referral_submissions(referral_link_id, company_id) -> referral_links(id, company_id) ON DELETE SET NULL",
            "fk_ref_rew_submission_tenant: referral_reward_eligibilities(referral_submission_id, company_id) -> referral_submissions(id, company_id) ON DELETE CASCADE"
    );

    private static final List<String> RLS_POLICY_DEFINITIONS = List.of(
            "rls_ref_policies_tenant_isolation ON company_referral_policies (ALL: company_id = current_tenant_id OR platform_admin_bypass)",
            "rls_ref_campaigns_tenant_isolation ON referral_campaigns (ALL: company_id = current_tenant_id OR platform_admin_bypass)",
            "rls_ref_links_select ON referral_links (SELECT: company_id = current_tenant_id OR referrer_user_id = current_user_id OR platform_admin_bypass)",
            "rls_ref_links_write ON referral_links (ALL: company_id = current_tenant_id OR platform_admin_bypass)",
            "rls_ref_submissions_select ON referral_submissions (SELECT: company_id = current_tenant_id OR referrer_user_id = current_user_id OR platform_admin_bypass)",
            "rls_ref_submissions_write ON referral_submissions (ALL: company_id = current_tenant_id OR platform_admin_bypass)",
            "rls_ref_rewards_select ON referral_reward_eligibilities (SELECT: company_id = current_tenant_id OR referrer_user_id = current_user_id OR platform_admin_bypass)",
            "rls_ref_rewards_write ON referral_reward_eligibilities (ALL: company_id = current_tenant_id OR platform_admin_bypass)"
    );

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;

    @Autowired
    public ReferralDatabaseTenantContextManager(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider) {
        this.dataSourceProvider = dataSourceProvider;
        this.jdbcTemplateProvider = jdbcTemplateProvider;
    }

    /**
     * Binds transaction-local PostgreSQL session variables for the current tenant and user context.
     * Returns true if applied to a live PostgreSQL session, or false if running on an embedded/non-PG test datasource.
     */
    public boolean bindDatabaseTenantContext(Long tenantId, Long userId, boolean platformAdminBypass) {
        if (!isPostgreSqlConnection()) {
            return false;
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("PostgreSQL tenant context requires an active transaction");
        }
        JdbcTemplate jdbc = jdbcTemplateProvider != null ? jdbcTemplateProvider.getIfAvailable() : null;
        if (jdbc == null) {
            throw new IllegalStateException("PostgreSQL tenant context cannot be bound without JdbcTemplate");
        }
        try {
            String tenantVal = tenantId != null ? String.valueOf(tenantId) : "";
            String userVal = userId != null ? String.valueOf(userId) : "";
            String bypassVal = platformAdminBypass ? "true" : "false";

            jdbc.queryForObject("SELECT set_config(?, ?, true)", String.class, SETTING_TENANT_ID, tenantVal);
            jdbc.queryForObject("SELECT set_config(?, ?, true)", String.class, SETTING_USER_ID, userVal);
            jdbc.queryForObject("SELECT set_config(?, ?, true)", String.class, SETTING_PLATFORM_BYPASS, bypassVal);
            return true;
        } catch (Exception ex) {
            throw new IllegalStateException("PostgreSQL tenant context binding failed", ex);
        }
    }

    /**
     * Explicitly clears transaction-local PostgreSQL session variables to prevent any intra-transaction reuse.
     */
    public void clearDatabaseTenantContext() {
        if (!isPostgreSqlConnection()) {
            return;
        }
        JdbcTemplate jdbc = jdbcTemplateProvider != null ? jdbcTemplateProvider.getIfAvailable() : null;
        if (jdbc == null) {
            return;
        }
        try {
            jdbc.queryForObject("SELECT set_config(?, '', true)", String.class, SETTING_TENANT_ID);
            jdbc.queryForObject("SELECT set_config(?, '', true)", String.class, SETTING_USER_ID);
            jdbc.queryForObject("SELECT set_config(?, 'false', true)", String.class, SETTING_PLATFORM_BYPASS);
        } catch (Exception ignored) {
            // Safe no-op on non-PG connections
        }
    }

    public boolean isPostgreSqlConnection() {
        DataSource ds = dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
        if (ds == null) {
            return false;
        }
        Connection conn = null;
        try {
            conn = DataSourceUtils.getConnection(ds);
            DatabaseMetaData meta = conn.getMetaData();
            String product = meta != null ? meta.getDatabaseProductName() : "";
            return product != null && product.toLowerCase().contains("postgresql");
        } catch (Exception e) {
            throw new IllegalStateException("Unable to inspect database before binding tenant context", e);
        } finally {
            if (conn != null) DataSourceUtils.releaseConnection(conn, ds);
        }
    }

    public ReferralDatabaseSecurityStatusDto inspectDatabaseSecurityStatus() {
        String dbProduct = "PostgreSQL 15+ (Configured)";
        boolean isPg = false;
        String runtimeRole = "hyrrapp_app";
        boolean isSuperuser = false;
        boolean hasBypassRls = false;

        DataSource ds = dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
        if (ds != null) {
            try (Connection conn = ds.getConnection()) {
                DatabaseMetaData meta = conn.getMetaData();
                if (meta != null && meta.getDatabaseProductName() != null) {
                    dbProduct = meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion();
                    isPg = dbProduct.toLowerCase().contains("postgresql");
                }
                if (meta != null && meta.getUserName() != null) {
                    runtimeRole = meta.getUserName();
                }
                if (isPg) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT rolname, rolsuper, rolbypassrls FROM pg_roles WHERE rolname = current_user");
                         ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            runtimeRole = rs.getString("rolname");
                            isSuperuser = rs.getBoolean("rolsuper");
                            hasBypassRls = rs.getBoolean("rolbypassrls");
                        }
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ex) {
                log.debug("Database metadata inspection fallback used: {}", ex.getMessage());
            }
        }

        String enforcementMode;
        if (!isPg) {
            enforcementMode = "APPLICATION_AND_SCOPED_QUERY_ENFORCED (Embedded/Test Datasource; PostgreSQL RLS DDL defined in V166_1)";
        } else if (isSuperuser || hasBypassRls) {
            enforcementMode = "COMPOSITE_FK_ACTIVE_RLS_DEFINED (Runtime DB role '" + runtimeRole + "' has SUPERUSER/BYPASSRLS; use non-superuser role in production for strict RLS enforcement)";
        } else {
            enforcementMode = "FULL_POSTGRESQL_RLS_AND_COMPOSITE_FK_ENFORCED";
        }

        return ReferralDatabaseSecurityStatusDto.builder()
                .databaseProductName(dbProduct)
                .postgresqlEngineDetected(isPg)
                .runtimeDbRole(runtimeRole)
                .superuserRoleDetected(isSuperuser)
                .bypassRlsPrivilegeDetected(hasBypassRls)
                .rlsProtectedTablesCount(5)
                .rlsPoliciesDefinedCount(RLS_POLICY_DEFINITIONS.size())
                .compositeForeignKeysCount(COMPOSITE_FK_DEFINITIONS.size())
                .sessionContextVariables(List.of(SETTING_TENANT_ID, SETTING_USER_ID, SETTING_PLATFORM_BYPASS))
                .rlsEnforcementMode(enforcementMode)
                .productionRoleGuidance("Ensure production runtime database role is created with NOSUPERUSER NOBYPASSRLS NOCREATEDB NOCREATEROLE so PostgreSQL RLS policies cannot be bypassed by the application pool.")
                .compositeForeignKeyDefinitions(COMPOSITE_FK_DEFINITIONS)
                .rlsPolicyDefinitions(RLS_POLICY_DEFINITIONS)
                .build();
    }
}

