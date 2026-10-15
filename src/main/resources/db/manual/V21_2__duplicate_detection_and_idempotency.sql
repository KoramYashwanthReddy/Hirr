-- Module 21: Duplicate Detection, Conflict Resolution & Idempotency
-- Migration script for manual execution or pipeline deployment.

BEGIN;

-- 1. API Idempotency Records
CREATE TABLE IF NOT EXISTS api_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL,
    actor_email VARCHAR(120) NOT NULL,
    tenant_id VARCHAR(100),
    operation_type VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    response_status_code INT,
    response_payload TEXT,
    resource_id VARCHAR(100),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT uk_idemp_key_op_actor UNIQUE (idempotency_key, operation_type, actor_email)
);

CREATE INDEX IF NOT EXISTS idx_idemp_status ON api_idempotency_records (status);
CREATE INDEX IF NOT EXISTS idx_idemp_expires_at ON api_idempotency_records (expires_at);

-- 2. Company Duplicate Investigations
CREATE TABLE IF NOT EXISTS company_duplicate_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_number VARCHAR(64) NOT NULL UNIQUE,
    verification_case_id BIGINT REFERENCES company_verification_cases(id) ON DELETE SET NULL,
    candidate_company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    matched_company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    matched_case_id BIGINT REFERENCES company_verification_cases(id) ON DELETE SET NULL,
    confidence VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DETECTED',
    match_score NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
    matched_identifiers VARCHAR(500),
    match_reasons TEXT,
    assigned_reviewer_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    resolution_action VARCHAR(40),
    resolution_notes TEXT,
    resolved_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dup_inv_case_id ON company_duplicate_investigations (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_dup_inv_candidate_comp ON company_duplicate_investigations (candidate_company_id);
CREATE INDEX IF NOT EXISTS idx_dup_inv_matched_comp ON company_duplicate_investigations (matched_company_id);
CREATE INDEX IF NOT EXISTS idx_dup_inv_status ON company_duplicate_investigations (status);
CREATE INDEX IF NOT EXISTS idx_dup_inv_confidence ON company_duplicate_investigations (confidence);

-- 3. Normalized Identifier & Domain Indexes
CREATE INDEX IF NOT EXISTS idx_companies_norm_reg_no ON companies (UPPER(TRIM(business_registration_no)))
    WHERE business_registration_no IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_companies_norm_tax_id ON companies (UPPER(TRIM(tax_id_ein)))
    WHERE tax_id_ein IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_companies_norm_domain ON companies (LOWER(TRIM(domain)))
    WHERE domain IS NOT NULL;

-- 4. Checksum Index on Verification Documents
CREATE INDEX IF NOT EXISTS idx_verif_docs_checksum ON verification_documents (checksum)
    WHERE checksum IS NOT NULL;

COMMIT;
