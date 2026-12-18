-- Reconcile remaining missing entity columns detected by JPA @Entity vs DB schema audit
ALTER TABLE corrective_preventive_actions
    ADD COLUMN IF NOT EXISTS created_by_user_id VARCHAR(128),
    ADD COLUMN IF NOT EXISTS implementation_notes TEXT,
    ADD COLUMN IF NOT EXISTS rationale TEXT,
    ADD COLUMN IF NOT EXISTS requires_rework BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS rework_guidance TEXT,
    ADD COLUMN IF NOT EXISTS tracking_ticket_url VARCHAR(500);

ALTER TABLE post_incident_reviews
    ADD COLUMN IF NOT EXISTS created_by_user_id VARCHAR(128),
    ADD COLUMN IF NOT EXISTS executive_summary TEXT,
    ADD COLUMN IF NOT EXISTS meeting_conducted_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS meeting_notes TEXT,
    ADD COLUMN IF NOT EXISTS meeting_scheduled_at TIMESTAMP WITHOUT TIME ZONE;

ALTER TABLE referral_reward_compensation_records
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE review_audit_logs
    ADD COLUMN IF NOT EXISTS entity_id BIGINT,
    ADD COLUMN IF NOT EXISTS entity_type VARCHAR(100);

ALTER TABLE review_evidence_references
    ADD COLUMN IF NOT EXISTS evidence_title VARCHAR(255),
    ADD COLUMN IF NOT EXISTS file_hash_sha256 VARCHAR(128),
    ADD COLUMN IF NOT EXISTS notes TEXT,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS uri_or_location VARCHAR(1000);

ALTER TABLE review_findings
    ADD COLUMN IF NOT EXISTS detailed_explanation TEXT,
    ADD COLUMN IF NOT EXISTS evidence_summary TEXT,
    ADD COLUMN IF NOT EXISTS is_primary_root_cause BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS sequence_order INTEGER NOT NULL DEFAULT 0;

ALTER TABLE review_participants
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE review_report_versions
    ADD COLUMN IF NOT EXISTS approval_notes TEXT,
    ADD COLUMN IF NOT EXISTS communication_evaluation TEXT,
    ADD COLUMN IF NOT EXISTS containment_evaluation TEXT,
    ADD COLUMN IF NOT EXISTS recommendations_json TEXT,
    ADD COLUMN IF NOT EXISTS report_title VARCHAR(255),
    ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS submitted_by_user_id VARCHAR(128),
    ADD COLUMN IF NOT EXISTS technical_details_json TEXT,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS where_we_got_lucky TEXT;

ALTER TABLE review_timeline_annotations
    ADD COLUMN IF NOT EXISTS annotation_type VARCHAR(64),
    ADD COLUMN IF NOT EXISTS is_milestone BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE tenant_security_policies
    ADD COLUMN IF NOT EXISTS anti_idor_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS cross_company_allowed BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS default_mode VARCHAR(64) NOT NULL DEFAULT 'FAIL_CLOSED',
    ADD COLUMN IF NOT EXISTS masking_status VARCHAR(32) NOT NULL DEFAULT 'NOT_FOUND_404',
    ADD COLUMN IF NOT EXISTS policy_name VARCHAR(255);
