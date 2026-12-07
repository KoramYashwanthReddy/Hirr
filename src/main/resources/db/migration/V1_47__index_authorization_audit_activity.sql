CREATE INDEX IF NOT EXISTS idx_audit_evt_auth_company_time
    ON app_audit_platform_events(company_id, recorded_at DESC)
    WHERE event_category = 'AUTHORIZATION';
