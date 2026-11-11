-- =============================================================================
-- Migration: V189_1__referral_resume_completeness_validation_and_eligibility.sql
-- Module 29: Resume Completeness Validation & Referral Eligibility Gate
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE RESUME COMPLETENESS POLICIES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_completeness_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    scope VARCHAR(32) NOT NULL DEFAULT 'PLATFORM_DEFAULT',
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE CASCADE,
    campaign_id BIGINT REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    active_version INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    rules_config TEXT NOT NULL,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_rrcp_scope CHECK (scope IN ('PLATFORM_DEFAULT', 'COMPANY', 'JOB', 'CAMPAIGN')),
    CONSTRAINT chk_rrcp_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED'))
);

CREATE INDEX IF NOT EXISTS idx_rrcp_scope ON referral_resume_completeness_policies(scope);
CREATE INDEX IF NOT EXISTS idx_rrcp_company ON referral_resume_completeness_policies(company_id);
CREATE INDEX IF NOT EXISTS idx_rrcp_job ON referral_resume_completeness_policies(job_id);
CREATE INDEX IF NOT EXISTS idx_rrcp_campaign ON referral_resume_completeness_policies(campaign_id);
CREATE INDEX IF NOT EXISTS idx_rrcp_status ON referral_resume_completeness_policies(status);

-- 2. CREATE POLICY VERSIONS (IMMUTABLE SNAPSHOTS) TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_completeness_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES referral_resume_completeness_policies(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    rules_config TEXT NOT NULL,
    change_summary TEXT,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_rrcpv_policy_ver UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_rrcpv_policy_id ON referral_resume_completeness_policy_versions(policy_id);

-- 3. CREATE REFERRAL RESUME VALIDATIONS (EVALUATION AUDIT) TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_validations (
    id BIGSERIAL PRIMARY KEY,
    validation_reference VARCHAR(64) NOT NULL UNIQUE,
    referral_submission_id BIGINT REFERENCES referral_submissions(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    campaign_id BIGINT REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    resume_version INT NOT NULL DEFAULT 1,
    policy_id BIGINT NOT NULL REFERENCES referral_resume_completeness_policies(id) ON DELETE RESTRICT,
    policy_version INT NOT NULL DEFAULT 1,
    completeness_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    eligibility_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    passed_rules_count INT NOT NULL DEFAULT 0,
    failed_rules_count INT NOT NULL DEFAULT 0,
    warning_rules_count INT NOT NULL DEFAULT 0,
    blocking_failures_count INT NOT NULL DEFAULT 0,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    is_stale BOOLEAN NOT NULL DEFAULT FALSE,
    trigger_source VARCHAR(64) NOT NULL DEFAULT 'SUBMISSION_PREFLIGHT',
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_rrv_completeness CHECK (completeness_status IN (
        'COMPLETE', 'INCOMPLETE', 'PENDING', 'REQUIRES_REVIEW', 'ERROR'
    )),
    CONSTRAINT chk_rrv_eligibility CHECK (eligibility_status IN (
        'ELIGIBLE', 'INELIGIBLE', 'PENDING', 'REQUIRES_REVIEW'
    )),
    CONSTRAINT chk_rrv_trigger CHECK (trigger_source IN (
        'SUBMISSION_PREFLIGHT', 'BACKGROUND_EVENT', 'RECRUITER_MANUAL', 'POLICY_CHANGE', 'CANDIDATE_RECHECK'
    ))
);

CREATE INDEX IF NOT EXISTS idx_rrv_submission ON referral_resume_validations(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_rrv_candidate ON referral_resume_validations(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_rrv_company ON referral_resume_validations(company_id);
CREATE INDEX IF NOT EXISTS idx_rrv_current ON referral_resume_validations(is_current);
CREATE INDEX IF NOT EXISTS idx_rrv_status ON referral_resume_validations(completeness_status, eligibility_status);

-- 4. CREATE VALIDATION RULE RESULTS BREAKDOWN TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_validation_rule_results (
    id BIGSERIAL PRIMARY KEY,
    validation_id BIGINT NOT NULL REFERENCES referral_resume_validations(id) ON DELETE CASCADE,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'BLOCKING',
    outcome VARCHAR(32) NOT NULL DEFAULT 'UNKNOWN',
    field_name VARCHAR(64),
    remediation_guidance TEXT,
    actual_value TEXT,
    expected_condition TEXT,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_rrvrr_severity CHECK (severity IN ('BLOCKING', 'WARNING', 'INFORMATIONAL')),
    CONSTRAINT chk_rrvrr_outcome CHECK (outcome IN ('PASS', 'FAIL', 'WARNING', 'NOT_APPLICABLE', 'UNKNOWN'))
);

CREATE INDEX IF NOT EXISTS idx_rrvrr_validation_id ON referral_resume_validation_rule_results(validation_id);
CREATE INDEX IF NOT EXISTS idx_rrvrr_rule_code ON referral_resume_validation_rule_results(rule_code);

-- 5. SEED INITIAL PLATFORM DEFAULT COMPLETENESS POLICY & VERSION 1
-- =============================================================================
INSERT INTO referral_resume_completeness_policies (
    policy_code, name, description, scope, active_version, status, rules_config
) VALUES (
    'POLICY_PLATFORM_DEFAULT',
    'Platform Default Referral Resume Completeness Policy',
    'Standard platform-wide baseline completeness criteria required for referred candidate resume profiles.',
    'PLATFORM_DEFAULT',
    1,
    'ACTIVE',
    '[
        {"ruleCode": "RESUME_UPLOADED", "ruleName": "Resume File Present", "severity": "BLOCKING", "enabled": true, "remediationGuidance": "Candidate must upload a valid resume document."},
        {"ruleCode": "PROCESSING_COMPLETED", "ruleName": "Resume Processing Succeeded", "severity": "BLOCKING", "enabled": true, "remediationGuidance": "Resume parsing and intelligence extraction must complete without fatal errors."},
        {"ruleCode": "CANDIDATE_NAME_REQUIRED", "ruleName": "Candidate Full Name Available", "severity": "BLOCKING", "enabled": true, "fieldName": "fullName", "remediationGuidance": "Candidate name could not be identified. Please update your profile or re-upload with clear personal details."},
        {"ruleCode": "EMAIL_REQUIRED", "ruleName": "Candidate Email Address Present", "severity": "BLOCKING", "enabled": true, "fieldName": "email", "remediationGuidance": "A valid candidate contact email address is required."},
        {"ruleCode": "PHONE_REQUIRED", "ruleName": "Candidate Phone Number Present", "severity": "WARNING", "enabled": true, "fieldName": "phone", "remediationGuidance": "A phone number helps recruiters contact you quickly for scheduling."},
        {"ruleCode": "SUMMARY_REQUIRED", "ruleName": "Professional Summary Present", "severity": "INFORMATIONAL", "enabled": true, "fieldName": "summary", "remediationGuidance": "Adding a concise professional summary highlights your career objectives."},
        {"ruleCode": "EXPERIENCE_REQUIRED", "ruleName": "Work Experience Records", "severity": "WARNING", "enabled": true, "fieldName": "workExperiences", "minCount": 1, "remediationGuidance": "Include at least one past work experience entry to improve referral match confidence."},
        {"ruleCode": "EDUCATION_REQUIRED", "ruleName": "Education or Qualification Records", "severity": "WARNING", "enabled": true, "fieldName": "qualifications", "minCount": 1, "remediationGuidance": "Adding education or certifications helps recruiters verify role qualifications."},
        {"ruleCode": "SKILLS_REQUIRED", "ruleName": "Extracted Canonical Skills", "severity": "BLOCKING", "enabled": true, "fieldName": "skills", "minCount": 1, "remediationGuidance": "At least one recognized technical skill must be extracted from the resume."},
        {"ruleCode": "MINIMUM_QUALITY_SCORE", "ruleName": "Resume Quality Threshold", "severity": "WARNING", "enabled": true, "threshold": 50, "remediationGuidance": "Your resume quality score is below recommended threshold (50/100). Check formatting and section clarity."}
    ]'
) ON CONFLICT (policy_code) DO NOTHING;

INSERT INTO referral_resume_completeness_policy_versions (
    policy_id, version_number, rules_config, change_summary, effective_from
)
SELECT id, 1, rules_config, 'Initial platform default resume completeness baseline version 1', CURRENT_TIMESTAMP
FROM referral_resume_completeness_policies
WHERE policy_code = 'POLICY_PLATFORM_DEFAULT'
ON CONFLICT (policy_id, version_number) DO NOTHING;

-- 6. REGISTER MIGRATION IN LEDGER (Rank 26)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    26,
    'V189_1__referral_resume_completeness_validation_and_eligibility.sql',
    29,
    'Resume Completeness Validation & Referral Eligibility Gate',
    'b2c3d4e5f60718293a4b5c6d7e8f90a1',
    'SYSTEM_BOOTSTRAP',
    92,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

