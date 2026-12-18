-- =============================================================================
-- Migration: V182_1__disposable_email_detection_and_suspicious_account_screening.sql
-- Module 22: Disposable Email Detection & Suspicious Account Screening
-- Phase 2 — Advanced Referral Campaigns & Attribution Engine
-- =============================================================================

-- 1. CREATE EMAIL DOMAIN CLASSIFICATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS email_domain_classifications (
    id BIGSERIAL PRIMARY KEY,
    domain VARCHAR(255) NOT NULL UNIQUE,
    classification VARCHAR(50) NOT NULL DEFAULT 'UNKNOWN',
    source_type VARCHAR(50) NOT NULL DEFAULT 'APPROVED_LOCAL_LIST',
    source_reference VARCHAR(100),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    effective_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    last_checked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version VARCHAR(50) NOT NULL DEFAULT 'v1.0.0',
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_email_domain_class ON email_domain_classifications(classification);
CREATE INDEX IF NOT EXISTS idx_email_domain_active ON email_domain_classifications(active);
CREATE INDEX IF NOT EXISTS idx_email_domain_name ON email_domain_classifications(domain);

-- 2. SEED CURATED LOCAL LIST OF KNOWN DISPOSABLE EMAIL DOMAINS
-- =============================================================================
INSERT INTO email_domain_classifications (
    domain, classification, source_type, source_reference, active, notes
) VALUES
    ('mailinator.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Public disposable inbox service'),
    ('10minutemail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Temporary 10-minute inbox'),
    ('tempmail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable temporary email service'),
    ('guerrillamail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable temporary email service'),
    ('throwawaymail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable throwaway inbox service'),
    ('yopmail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable public email generator'),
    ('trashmail.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Temporary disposable forwarding service'),
    ('fakeinbox.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable inbox service'),
    ('sharklasers.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'GuerrillaMail domain alias'),
    ('dispostable.com', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable email generator service'),
    ('temp-mail.org', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable temporary email address service'),
    ('maildrop.cc', 'KNOWN_DISPOSABLE', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Disposable inbox provider'),
    ('privaterelay.appleid.com', 'KNOWN_RELAY', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Apple Hide My Email private relay domain'),
    ('mozmail.com', 'KNOWN_RELAY', 'APPROVED_LOCAL_LIST', 'SYSTEM_SEED_M22', TRUE, 'Firefox Relay privacy email alias')
ON CONFLICT (domain) DO NOTHING;

-- 3. CREATE ACCOUNT SCREENING CASES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS account_screening_cases (
    id BIGSERIAL PRIMARY KEY,
    screening_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    subject_type VARCHAR(50) NOT NULL DEFAULT 'ACCOUNT',
    subject_id BIGINT,
    subject_email VARCHAR(255),
    normalized_domain VARCHAR(255),
    referral_id BIGINT NULL,
    screening_status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    overall_classification VARCHAR(50) NOT NULL DEFAULT 'CLEAR',
    screened_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    rule_version VARCHAR(50) NOT NULL DEFAULT 'v1.0.0',
    correlation_id VARCHAR(64),
    total_findings_count INTEGER DEFAULT 0,
    summary_outcome TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_screen_cases_ref ON account_screening_cases(screening_reference);
CREATE INDEX IF NOT EXISTS idx_screen_cases_company ON account_screening_cases(company_id);
CREATE INDEX IF NOT EXISTS idx_screen_cases_subject ON account_screening_cases(subject_type, subject_id);
CREATE INDEX IF NOT EXISTS idx_screen_cases_email ON account_screening_cases(subject_email);
CREATE INDEX IF NOT EXISTS idx_screen_cases_domain ON account_screening_cases(normalized_domain);
CREATE INDEX IF NOT EXISTS idx_screen_cases_referral ON account_screening_cases(referral_id);
CREATE INDEX IF NOT EXISTS idx_screen_cases_class ON account_screening_cases(overall_classification);

-- 4. CREATE ACCOUNT SCREENING FINDINGS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS account_screening_findings (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES account_screening_cases(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    reason_code VARCHAR(100) NOT NULL,
    evidence_category VARCHAR(50) NOT NULL,
    evidence_reference VARCHAR(255),
    confidence_level VARCHAR(50) NOT NULL DEFAULT 'MEDIUM',
    source_reference VARCHAR(100),
    rule_version VARCHAR(50) NOT NULL DEFAULT 'v1.0.0',
    explanation TEXT NOT NULL,
    detected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_screen_findings_case ON account_screening_findings(case_id);
CREATE INDEX IF NOT EXISTS idx_screen_findings_company ON account_screening_findings(company_id);
CREATE INDEX IF NOT EXISTS idx_screen_findings_code ON account_screening_findings(reason_code);

-- 5. SEED MODULE 22 RISK RULES INTO REFERRAL RISK RULES (when referral_risk_rules exists)
-- =============================================================================
DO $$
BEGIN
    IF to_regclass('public.referral_risk_rules') IS NOT NULL THEN
        INSERT INTO referral_risk_rules (
            rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
        ) VALUES
            ('DISPOSABLE_EMAIL_DOMAIN', 'Disposable Email Domain Detected', 'Participant uses a known throwaway, temporary or disposable email domain.', 'EMAIL_INTEGRITY', 30, 'HIGH', 'DISPOSABLE_EMAIL_DETECTED', TRUE, 1),
            ('SUSPICIOUS_UNVERIFIED_ACCOUNT', 'Unverified Suspicious Account Screening', 'Candidate or participant account is unverified with suspicious registration characteristics.', 'EMAIL_INTEGRITY', 20, 'MEDIUM', 'UNVERIFIED_SUSPICIOUS_ACCOUNT', TRUE, 1),
            ('SUSPICIOUS_ACCOUNT_PROFILE_INCONSISTENCY', 'Account State Inconsistency Detected', 'Account is deactivated, suspended, or flagged with elevated screening concerns.', 'EMAIL_INTEGRITY', 25, 'MEDIUM', 'ACCOUNT_STATE_INCONSISTENCY', TRUE, 1)
        ON CONFLICT (rule_code) DO NOTHING;
    END IF;
    IF to_regclass('public.referral_schema_migrations') IS NOT NULL THEN
        INSERT INTO referral_schema_migrations (
            version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
        ) VALUES (
            19,
            'V182_1__disposable_email_detection_and_suspicious_account_screening.sql',
            22,
            'Disposable Email Detection & Suspicious Account Screening',
            'e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7',
            'SYSTEM_BOOTSTRAP',
            70,
            TRUE
        ) ON CONFLICT (version_rank) DO NOTHING;
    END IF;
END $$;

