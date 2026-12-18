-- Align 5 referral audit/bounty columns from JSONB to TEXT to match JPA @Column(columnDefinition = "TEXT")
ALTER TABLE referral_bounty_policy_audit_logs
    ALTER COLUMN details_json TYPE TEXT USING details_json::text;

ALTER TABLE referral_bounty_policy_versions
    ALTER COLUMN tiers_snapshot TYPE TEXT USING tiers_snapshot::text;

ALTER TABLE referral_bounty_tiers
    ALTER COLUMN conditions_json TYPE TEXT USING conditions_json::text;

ALTER TABLE referral_currency_audit_logs
    ALTER COLUMN details_json TYPE TEXT USING details_json::text;

ALTER TABLE referral_distribution_audit_logs
    ALTER COLUMN details_json TYPE TEXT USING details_json::text;
