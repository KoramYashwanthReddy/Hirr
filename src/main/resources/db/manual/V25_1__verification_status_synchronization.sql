-- MODULE 25: Company Verification Status Synchronization
-- Authoritative sync tracking, aggregate versions, and synchronization audit

ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS last_synced_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS sync_status VARCHAR(30) DEFAULT 'SYNCED';
CREATE INDEX IF NOT EXISTS idx_verif_cases_sync ON company_verification_cases (sync_status, last_synced_at);

CREATE TABLE IF NOT EXISTS company_verification_sync_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    aggregate_version BIGINT NOT NULL,
    actor_email VARCHAR(150),
    sync_status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    details TEXT,
    idempotency_key VARCHAR(150) UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_verif_sync_company_case ON company_verification_sync_events (company_id, case_id);
CREATE INDEX IF NOT EXISTS idx_verif_sync_created_at ON company_verification_sync_events (created_at DESC);
