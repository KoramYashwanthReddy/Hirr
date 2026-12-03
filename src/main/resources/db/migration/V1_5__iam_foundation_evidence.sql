CREATE TABLE IF NOT EXISTS iam_foundation_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) NOT NULL,
    evidence_type VARCHAR(64) NOT NULL,
    subject_type VARCHAR(64) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    verification_status VARCHAR(32) NOT NULL,
    source VARCHAR(256) NOT NULL,
    sanitized_summary TEXT NOT NULL,
    details_json TEXT NOT NULL,
    verified_by VARCHAR(160),
    verified_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_iam_foundation_evidence_id UNIQUE (evidence_id),
    CONSTRAINT chk_iam_foundation_evidence_status CHECK (verification_status IN ('VERIFIED', 'IMPLEMENTED_BUT_UNVERIFIED', 'UNVERIFIED', 'CONFLICT'))
);

CREATE INDEX IF NOT EXISTS idx_iam_foundation_evidence_subject
    ON iam_foundation_evidence (subject_type, subject_id, verified_at DESC);

CREATE INDEX IF NOT EXISTS idx_iam_foundation_evidence_type_status
    ON iam_foundation_evidence (evidence_type, verification_status, verified_at DESC);
