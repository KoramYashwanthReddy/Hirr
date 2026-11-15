-- ====================================================================
-- MODULE 38: Meaningful Recruiter Response Measurement, Historical Aggregation & Confidence Rules
-- Migration: V224_1__meaningful_recruiter_response_measurement_and_confidence.sql
-- Description: Creates responsiveness snapshot table for high-throughput public views,
--              historical trend tracking, unanswered application accounting, and evidence sufficiency audits.
-- ====================================================================

CREATE TABLE IF NOT EXISTS recruiter_responsiveness_snapshots (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    observation_window_days INT NOT NULL DEFAULT 180,
    total_applications_observed INT NOT NULL DEFAULT 0,
    eligible_applications_count INT NOT NULL DEFAULT 0,
    responded_applications_count INT NOT NULL DEFAULT 0,
    unanswered_applications_count INT NOT NULL DEFAULT 0,
    withdrawn_applications_count INT NOT NULL DEFAULT 0,
    response_rate_pct NUMERIC(5, 2),
    median_response_days NUMERIC(6, 2),
    median_response_hours NUMERIC(7, 2),
    average_response_days NUMERIC(6, 2),
    average_response_hours NUMERIC(7, 2),
    compliance_rate_pct NUMERIC(5, 2),
    evidence_sufficiency VARCHAR(30) NOT NULL,
    public_display_mode VARCHAR(30) NOT NULL,
    is_publicly_displayable BOOLEAN NOT NULL DEFAULT FALSE,
    evidence_caveat_text TEXT,
    methodology_version VARCHAR(20) NOT NULL DEFAULT 'v38.1.0',
    calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL DEFAULT (CURRENT_TIMESTAMP + INTERVAL '6 hours')
);

CREATE INDEX IF NOT EXISTS idx_rrs_company_window ON recruiter_responsiveness_snapshots (company_id, observation_window_days);
CREATE INDEX IF NOT EXISTS idx_rrs_job_window ON recruiter_responsiveness_snapshots (job_id, observation_window_days);
CREATE INDEX IF NOT EXISTS idx_rrs_calculated_at ON recruiter_responsiveness_snapshots (calculated_at DESC);
CREATE INDEX IF NOT EXISTS idx_rrs_expires_at ON recruiter_responsiveness_snapshots (expires_at ASC);

