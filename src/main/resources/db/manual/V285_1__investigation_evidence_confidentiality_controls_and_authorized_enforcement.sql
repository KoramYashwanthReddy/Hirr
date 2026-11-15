-- =====================================================================================
-- HirrApp Migration V285_1
-- Phase 15 — Trust, Safety & Confidential Investigations
-- Module 74: Investigation Evidence, Confidentiality Controls & Authorized Enforcement
-- =====================================================================================

-- 1. Investigation Evidence Registry
CREATE TABLE IF NOT EXISTS trust_safety_evidence_items (
    id BIGSERIAL PRIMARY KEY,
    evidence_reference VARCHAR(64) NOT NULL UNIQUE,
    investigation_id BIGINT NOT NULL,
    investigation_reference VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL DEFAULT 'COMMUNICATION_RECORD',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    source_type VARCHAR(64) NOT NULL DEFAULT 'USER_SUBMITTED',
    source_reference VARCHAR(255),
    source_record_id BIGINT,
    sensitivity_level VARCHAR(64) NOT NULL DEFAULT 'STANDARD_INTERNAL',
    status VARCHAR(64) NOT NULL DEFAULT 'REGISTERED',
    storage_key VARCHAR(1024),
    original_filename VARCHAR(255),
    media_type VARCHAR(128),
    file_size_bytes BIGINT DEFAULT 0,
    sha256_digest VARCHAR(64),
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    last_verified_at TIMESTAMP,
    registered_by_id VARCHAR(64) NOT NULL,
    registered_by_name VARCHAR(255) NOT NULL,
    registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_tsei_investigation FOREIGN KEY (investigation_id) REFERENCES trust_safety_investigations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tsei_investigation_id ON trust_safety_evidence_items(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsei_investigation_ref ON trust_safety_evidence_items(investigation_reference);
CREATE INDEX IF NOT EXISTS idx_tsei_evidence_type ON trust_safety_evidence_items(evidence_type);
CREATE INDEX IF NOT EXISTS idx_tsei_source_type ON trust_safety_evidence_items(source_type);
CREATE INDEX IF NOT EXISTS idx_tsei_sensitivity ON trust_safety_evidence_items(sensitivity_level);
CREATE INDEX IF NOT EXISTS idx_tsei_status ON trust_safety_evidence_items(status);
CREATE INDEX IF NOT EXISTS idx_tsei_registered_at ON trust_safety_evidence_items(registered_at);

-- 2. Evidence Cryptographic Integrity Logs
CREATE TABLE IF NOT EXISTS trust_safety_evidence_integrity_logs (
    id BIGSERIAL PRIMARY KEY,
    evidence_id BIGINT NOT NULL,
    evidence_reference VARCHAR(64) NOT NULL,
    expected_digest VARCHAR(64) NOT NULL,
    computed_digest VARCHAR(64) NOT NULL,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    verified_by_id VARCHAR(64) NOT NULL,
    verified_by_name VARCHAR(255) NOT NULL,
    notes TEXT,
    verified_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tseil_evidence FOREIGN KEY (evidence_id) REFERENCES trust_safety_evidence_items(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tseil_evidence_id ON trust_safety_evidence_integrity_logs(evidence_id);
CREATE INDEX IF NOT EXISTS idx_tseil_evidence_ref ON trust_safety_evidence_integrity_logs(evidence_reference);
CREATE INDEX IF NOT EXISTS idx_tseil_status ON trust_safety_evidence_integrity_logs(verification_status);

-- 3. Evidence Handling History (Chain of Custody)
CREATE TABLE IF NOT EXISTS trust_safety_evidence_handling_history (
    id BIGSERIAL PRIMARY KEY,
    evidence_id BIGINT NOT NULL,
    evidence_reference VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    reason TEXT,
    previous_value TEXT,
    new_value TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tsehh_evidence FOREIGN KEY (evidence_id) REFERENCES trust_safety_evidence_items(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tsehh_evidence_id ON trust_safety_evidence_handling_history(evidence_id);
CREATE INDEX IF NOT EXISTS idx_tsehh_evidence_ref ON trust_safety_evidence_handling_history(evidence_reference);
CREATE INDEX IF NOT EXISTS idx_tsehh_action_type ON trust_safety_evidence_handling_history(action_type);

-- 4. Scoped Confidentiality Access Grants
CREATE TABLE IF NOT EXISTS trust_safety_access_grants (
    id BIGSERIAL PRIMARY KEY,
    grant_reference VARCHAR(64) NOT NULL UNIQUE,
    investigation_id BIGINT NOT NULL,
    investigation_reference VARCHAR(64) NOT NULL,
    evidence_id BIGINT,
    evidence_reference VARCHAR(64),
    granted_to_user_id BIGINT NOT NULL,
    granted_to_email VARCHAR(255) NOT NULL,
    permitted_operations VARCHAR(255) NOT NULL DEFAULT 'VIEW_METADATA',
    justification TEXT NOT NULL,
    granted_by_id VARCHAR(64) NOT NULL,
    granted_by_name VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_by_id VARCHAR(64),
    revoked_by_name VARCHAR(255),
    revoked_at TIMESTAMP,
    revocation_reason TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tsag_investigation FOREIGN KEY (investigation_id) REFERENCES trust_safety_investigations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tsag_investigation_id ON trust_safety_access_grants(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsag_user_id ON trust_safety_access_grants(granted_to_user_id);
CREATE INDEX IF NOT EXISTS idx_tsag_expires_at ON trust_safety_access_grants(expires_at);
CREATE INDEX IF NOT EXISTS idx_tsag_is_revoked ON trust_safety_access_grants(is_revoked);

-- 5. Authorized Enforcement Actions & Outcomes
CREATE TABLE IF NOT EXISTS trust_safety_enforcement_actions (
    id BIGSERIAL PRIMARY KEY,
    enforcement_reference VARCHAR(64) NOT NULL UNIQUE,
    investigation_id BIGINT NOT NULL,
    investigation_reference VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    target_name VARCHAR(255),
    action_type VARCHAR(64) NOT NULL,
    policy_reason_code VARCHAR(64) NOT NULL,
    factual_rationale TEXT NOT NULL,
    evidence_references VARCHAR(1024),
    scope_description TEXT,
    proposed_duration_days INTEGER DEFAULT 0,
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by_id VARCHAR(64),
    reviewed_by_name VARCHAR(255),
    reviewed_at TIMESTAMP,
    decision_reason TEXT,
    executed_by_id VARCHAR(64),
    executed_by_name VARCHAR(255),
    executed_at TIMESTAMP,
    execution_outcome VARCHAR(64),
    execution_result_details TEXT,
    idempotency_key VARCHAR(128) UNIQUE,
    execution_attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_tsea_investigation FOREIGN KEY (investigation_id) REFERENCES trust_safety_investigations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tsea_investigation_id ON trust_safety_enforcement_actions(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsea_target ON trust_safety_enforcement_actions(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_tsea_status ON trust_safety_enforcement_actions(status);
CREATE INDEX IF NOT EXISTS idx_tsea_action_type ON trust_safety_enforcement_actions(action_type);
CREATE INDEX IF NOT EXISTS idx_tsea_idempotency_key ON trust_safety_enforcement_actions(idempotency_key);

-- Baseline Seed Data for Verification & Auditing
INSERT INTO trust_safety_evidence_items (
    id, evidence_reference, investigation_id, investigation_reference,
    evidence_type, title, description, source_type, source_reference,
    source_record_id, sensitivity_level, status, storage_key, original_filename,
    media_type, file_size_bytes, sha256_digest, is_verified, last_verified_at,
    registered_by_id, registered_by_name, registered_at, updated_at
) VALUES (
    1, 'EVD-2026-0001', 1, 'TSI-2026-0001',
    'COMMUNICATION_RECORD', 'Candidate Solicitation Email Transcript',
    'Email correspondence showing unauthorized wire transfer requests from candidate.',
    'USER_SUBMITTED', 'MCR-2026-0001', 1, 'CONFIDENTIAL', 'ACCEPTED_FOR_CONSIDERATION',
    'evidence/2026/0001/transcript_wire_solicitation.txt', 'transcript_wire_solicitation.txt',
    'text/plain', 1420, 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    TRUE, CURRENT_TIMESTAMP,
    'SYSTEM', 'Lead Investigator', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_evidence_integrity_logs (
    id, evidence_id, evidence_reference, expected_digest, computed_digest,
    verification_status, verified_by_id, verified_by_name, notes, verified_at
) VALUES (
    1, 1, 'EVD-2026-0001',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    'VERIFIED', '201', 'Lead Investigator', 'Automated baseline integrity verification match.', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_evidence_handling_history (
    id, evidence_id, evidence_reference, action_type, actor_id, actor_name,
    actor_role, reason, previous_value, new_value, created_at
) VALUES (
    1, 1, 'EVD-2026-0001', 'REGISTERED', '201', 'Lead Investigator',
    'ROLE_TRUST_SAFETY_SPECIALIST', 'Initial evidence registered from User Report MCR-2026-0001.',
    NULL, 'REGISTERED', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_access_grants (
    id, grant_reference, investigation_id, investigation_reference,
    evidence_id, evidence_reference, granted_to_user_id, granted_to_email,
    permitted_operations, justification, granted_by_id, granted_by_name,
    expires_at, is_revoked, created_at
) VALUES (
    1, 'GRNT-2026-0001', 1, 'TSI-2026-0001',
    1, 'EVD-2026-0001', 202, 'compliance.lead@hyrrapp.internal',
    'ALL_PERMITTED', 'Cross-departmental integrity review required for enterprise recruiter case.',
    '201', 'Lead Investigator', CURRENT_TIMESTAMP + INTERVAL '14 days', FALSE, CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_enforcement_actions (
    id, enforcement_reference, investigation_id, investigation_reference,
    target_type, target_id, target_name, action_type, policy_reason_code,
    factual_rationale, evidence_references, scope_description,
    status, requested_by_id, requested_by_name, requested_at,
    reviewed_by_id, reviewed_by_name, reviewed_at, decision_reason,
    executed_by_id, executed_by_name, executed_at, execution_outcome,
    execution_result_details, idempotency_key, execution_attempts,
    created_at, updated_at
) VALUES (
    1, 'ENF-2026-0001', 1, 'TSI-2026-0001',
    'JOB_POSTING', 8801, 'Senior Cloud Architect',
    'REMOVE_JOB_POSTING', 'RECRUITMENT_SCAM_CONFIRMED',
    'Confirmed fraudulent fee solicitations directed towards applicants.',
    'EVD-2026-0001', 'Posting immediately unlisted from platform index.',
    'EXECUTED', '201', 'Lead Investigator', CURRENT_TIMESTAMP - INTERVAL '2 hours',
    '202', 'Trust & Safety Manager', CURRENT_TIMESTAMP - INTERVAL '1 hour',
    'Reviewed and verified against candidate complaint evidence.',
    '202', 'Trust & Safety Manager', CURRENT_TIMESTAMP - INTERVAL '45 minutes',
    'SUCCESS', 'Job posting removed via SuperAdminJobService integration.',
    'IDEM-ENF-2026-0001-EXEC', 1, CURRENT_TIMESTAMP - INTERVAL '2 hours', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

