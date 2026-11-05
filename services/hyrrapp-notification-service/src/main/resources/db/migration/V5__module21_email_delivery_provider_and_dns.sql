-- =============================================================================
-- Module 21: Email Delivery Service, Provider Submission Semantics,
--            Tenant Isolation & Idempotency Payload Tracking (V5)
-- =============================================================================

ALTER TABLE notification_delivery_records
    ADD COLUMN IF NOT EXISTS tenant_id BIGINT,
    ADD COLUMN IF NOT EXISTS sender_identity VARCHAR(255),
    ADD COLUMN IF NOT EXISTS submission_state VARCHAR(40),
    ADD COLUMN IF NOT EXISTS provider_id VARCHAR(60),
    ADD COLUMN IF NOT EXISTS error_code VARCHAR(60),
    ADD COLUMN IF NOT EXISTS template_id VARCHAR(100),
    ADD COLUMN IF NOT EXISTS template_version VARCHAR(30),
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(120),
    ADD COLUMN IF NOT EXISTS payload_sha256 VARCHAR(64),
    ADD COLUMN IF NOT EXISTS last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_deliv_rec_tenant_id ON notification_delivery_records (tenant_id);
CREATE INDEX IF NOT EXISTS idx_deliv_rec_sub_state ON notification_delivery_records (submission_state);

