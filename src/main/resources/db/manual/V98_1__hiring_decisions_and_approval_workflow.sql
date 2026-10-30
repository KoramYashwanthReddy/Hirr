-- ============================================================================
-- MODULE 24: HIRING DECISION, APPROVAL WORKFLOW & DECISION CONSISTENCY ENGINE
-- ============================================================================

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS workflow_status VARCHAR(50) DEFAULT 'PENDING_APPROVAL';
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS decision_type VARCHAR(50);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS is_superseded BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_by_id BIGINT REFERENCES hiring_decisions(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_decision_id BIGINT REFERENCES hiring_decisions(id);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_salary NUMERIC(15,2);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_currency VARCHAR(10);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_title VARCHAR(150);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS evidence_summary TEXT;
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS aggregate_evaluation_score NUMERIC(4,2);
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS consensus_recommendation VARCHAR(50);

CREATE INDEX IF NOT EXISTS idx_hd_workflow_status ON hiring_decisions(workflow_status);
CREATE INDEX IF NOT EXISTS idx_hd_is_superseded ON hiring_decisions(is_superseded);

CREATE TABLE IF NOT EXISTS hiring_decision_actions (
    id BIGSERIAL PRIMARY KEY,
    decision_id BIGINT NOT NULL REFERENCES hiring_decisions(id) ON DELETE CASCADE,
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

CREATE INDEX IF NOT EXISTS idx_hda_decision_id ON hiring_decision_actions(decision_id);
CREATE INDEX IF NOT EXISTS idx_hda_actor_id ON hiring_decision_actions(actor_id);
CREATE INDEX IF NOT EXISTS idx_hda_created_at ON hiring_decision_actions(created_at);

