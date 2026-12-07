package com.hyrrapp.common.tenant;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/** Rejects production startup when the referral identity database backstop can be bypassed. */
@Component
@RequiredArgsConstructor
public class ProductionReferralRlsValidator implements SmartInitializingSingleton {

    private final Environment environment;
    private final JdbcTemplate jdbc;

    @Override
    public void afterSingletonsInstantiated() {
        if (!isProduction()) return;
        validate();
    }

    public void validate() {
        try {
            Boolean safeRole = jdbc.queryForObject("""
                    SELECT NOT (rolsuper OR rolbypassrls)
                    FROM pg_roles WHERE rolname = current_user
                    """, Boolean.class);
            if (!Boolean.TRUE.equals(safeRole)) {
                throw new IllegalStateException("Production database role must have NOSUPERUSER and NOBYPASSRLS");
            }

            Integer protectedTables = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_class c
                    JOIN pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = current_schema()
                      AND c.relname IN ('referral_identity_evaluations', 'referral_identity_findings')
                      AND c.relrowsecurity AND c.relforcerowsecurity
                    """, Integer.class);
            if (protectedTables == null || protectedTables != 2) {
                throw new IllegalStateException("Production referral identity tables require forced row-level security");
            }

            Integer policies = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_policy p
                    JOIN pg_class c ON c.oid = p.polrelid
                    JOIN pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = current_schema()
                      AND p.polcmd = '*'
                      AND p.polqual IS NOT NULL AND p.polwithcheck IS NOT NULL
                      AND position('hyrrapp.current_tenant_id' in pg_get_expr(p.polqual, p.polrelid)) > 0
                      AND position('hyrrapp.current_tenant_id' in pg_get_expr(p.polwithcheck, p.polrelid)) > 0
                      AND ((p.polname LIKE '%_tenant_guard' AND NOT p.polpermissive)
                        OR (p.polname LIKE '%_tenant_access' AND p.polpermissive))
                      AND ((c.relname = 'referral_identity_evaluations'
                            AND p.polname IN ('rls_referral_identity_evaluations_tenant_guard', 'rls_referral_identity_evaluations_tenant_access'))
                        OR (c.relname = 'referral_identity_findings'
                            AND p.polname IN ('rls_referral_identity_findings_tenant_guard', 'rls_referral_identity_findings_tenant_access')))
                    """, Integer.class);
            if (policies == null || policies != 4) {
                throw new IllegalStateException("Production referral identity tenant policies are missing");
            }
        } catch (org.springframework.dao.DataAccessException ex) {
            throw new IllegalStateException("Unable to verify production referral identity RLS", ex);
        }
    }

    private boolean isProduction() {
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> profile.equalsIgnoreCase("prod") || profile.equalsIgnoreCase("production"))
                || "prod".equalsIgnoreCase(environment.getProperty("APP_ENV"))
                || "production".equalsIgnoreCase(environment.getProperty("APP_ENV"));
    }
}
