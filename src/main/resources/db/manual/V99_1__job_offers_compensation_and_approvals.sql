-- ============================================================================
-- MODULE 25: OFFER GENERATION, COMPENSATION RULES & APPROVAL MANAGEMENT
-- ============================================================================

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS decision_id BIGINT REFERENCES hiring_decisions(id);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS pay_period VARCHAR(30) DEFAULT 'ANNUAL';
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS proposed_start_date TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50) DEFAULT 'FULL_TIME';

-- Migrate existing DATE column type to TIMESTAMP WITHOUT TIME ZONE if needed
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'job_offers' 
          AND column_name = 'proposed_start_date' 
          AND data_type = 'date'
    ) THEN
        ALTER TABLE job_offers ALTER COLUMN proposed_start_date TYPE TIMESTAMP WITHOUT TIME ZONE USING proposed_start_date::timestamp;
    END IF;
END $$;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS requires_approval BOOLEAN DEFAULT TRUE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approver_id BIGINT REFERENCES users(id);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approver_name VARCHAR(150);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approval_notes TEXT;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS requires_compensation_exception BOOLEAN DEFAULT FALSE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS compensation_exception_reason TEXT;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS is_compensation_exception_approved BOOLEAN DEFAULT FALSE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS is_superseded BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS superseded_by_id BIGINT REFERENCES job_offers(id);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS superseded_offer_id BIGINT REFERENCES job_offers(id);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS submitted_by_user_id BIGINT REFERENCES users(id);

CREATE INDEX IF NOT EXISTS idx_jo_decision_id ON job_offers(decision_id);
CREATE INDEX IF NOT EXISTS idx_jo_is_superseded ON job_offers(is_superseded);
CREATE INDEX IF NOT EXISTS idx_jo_status_superseded ON job_offers(status, is_superseded);

CREATE TABLE IF NOT EXISTS job_offer_actions (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_name VARCHAR(150),
    actor_email VARCHAR(255),
    actor_role VARCHAR(50),
    previous_status VARCHAR(50),
    new_status VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_joa_offer_id ON job_offer_actions(offer_id);
CREATE INDEX IF NOT EXISTS idx_joa_actor_id ON job_offer_actions(actor_id);
CREATE INDEX IF NOT EXISTS idx_joa_created_at ON job_offer_actions(created_at);

