-- Module 19: Verification Bulk Actions, Multi-Select & Batch Processing
-- Idempotent DDL script for PostgreSQL 18.4

BEGIN;

CREATE TABLE IF NOT EXISTS verification_bulk_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_id VARCHAR(64) NOT NULL UNIQUE,
    action VARCHAR(50) NOT NULL,
    initiated_by_user_id BIGINT NOT NULL,
    initiated_by_email VARCHAR(150) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    total_items INT NOT NULL DEFAULT 0,
    processed_items INT NOT NULL DEFAULT 0,
    successful_items INT NOT NULL DEFAULT 0,
    failed_items INT NOT NULL DEFAULT 0,
    skipped_items INT NOT NULL DEFAULT 0,
    action_params_json TEXT,
    idempotency_key VARCHAR(255),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_verif_bulk_op_user FOREIGN KEY (initiated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_id ON verification_bulk_operations (operation_id);
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_status ON verification_bulk_operations (status);
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_user ON verification_bulk_operations (initiated_by_user_id);
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_idemp ON verification_bulk_operations (idempotency_key);
CREATE UNIQUE INDEX IF NOT EXISTS idx_verif_bulk_op_user_idemp_unique ON verification_bulk_operations (initiated_by_user_id, idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS verification_bulk_item_results (
    id BIGSERIAL PRIMARY KEY,
    bulk_operation_id BIGINT NOT NULL,
    case_id BIGINT NOT NULL,
    case_number VARCHAR(50),
    company_name VARCHAR(255),
    status VARCHAR(30) NOT NULL,
    message TEXT,
    retry_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_bulk_item_op FOREIGN KEY (bulk_operation_id) REFERENCES verification_bulk_operations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_op ON verification_bulk_item_results (bulk_operation_id);
CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_case ON verification_bulk_item_results (case_id);
CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_status ON verification_bulk_item_results (status);

COMMIT;
