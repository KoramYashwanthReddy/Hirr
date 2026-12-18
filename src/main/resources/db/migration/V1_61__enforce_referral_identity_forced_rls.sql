-- Enforce fail-closed forced row-level security on referral identity tables created in V1_57
DO $$
DECLARE
    target_table text;
    tenant_predicate text :=
        '(company_id = NULLIF(current_setting(''hyrrapp.current_tenant_id'', true), '''')::bigint '
        || 'OR current_setting(''hyrrapp.platform_admin_bypass'', true) = ''true'')';
BEGIN
    FOREACH target_table IN ARRAY ARRAY['referral_identity_evaluations', 'referral_identity_findings'] LOOP
        IF to_regclass(target_table) IS NOT NULL THEN
            EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', target_table);
            EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', target_table);
            EXECUTE format('DROP POLICY IF EXISTS %I ON %I',
                'app_tenant_isolation_policy_' || target_table, target_table);
            EXECUTE format('DROP POLICY IF EXISTS %I ON %I',
                'rls_' || target_table || '_tenant_guard', target_table);
            EXECUTE format('DROP POLICY IF EXISTS %I ON %I',
                'rls_' || target_table || '_tenant_access', target_table);

            EXECUTE format(
                'CREATE POLICY %I ON %I AS RESTRICTIVE FOR ALL USING (%s) WITH CHECK (%s)',
                'rls_' || target_table || '_tenant_guard', target_table,
                tenant_predicate, tenant_predicate);
            EXECUTE format(
                'CREATE POLICY %I ON %I AS PERMISSIVE FOR ALL USING (%s) WITH CHECK (%s)',
                'rls_' || target_table || '_tenant_access', target_table,
                tenant_predicate, tenant_predicate);
        END IF;
    END LOOP;
END $$;
