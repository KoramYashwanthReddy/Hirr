-- ============================================================================
-- MODULE 27: PRE-HIRE VERIFICATION, ONBOARDING PREREQUISITES & FINAL HIRING CONFIRMATION
-- ============================================================================

-- 1. Pre-Hire Requirement Templates
CREATE TABLE IF NOT EXISTS pre_hire_requirement_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    requirement_key VARCHAR(100) NOT NULL,
    requirement_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_required BOOLEAN NOT NULL DEFAULT TRUE,
    acceptable_document_types VARCHAR(150) DEFAULT 'PDF,PNG,JPEG',
    display_order INT DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_phrt_company_id ON pre_hire_requirement_templates(company_id);
CREATE INDEX IF NOT EXISTS idx_phrt_category ON pre_hire_requirement_templates(category);
CREATE INDEX IF NOT EXISTS idx_phrt_req_key ON pre_hire_requirement_templates(requirement_key);
CREATE INDEX IF NOT EXISTS idx_phrt_active ON pre_hire_requirement_templates(is_active);

-- 2. Pre-Hire Workflows
CREATE TABLE IF NOT EXISTS pre_hire_workflows (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    offer_id BIGINT NOT NULL REFERENCES job_offers(id),
    offer_version INT NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'INITIATED',
    readiness_status VARCHAR(50) NOT NULL DEFAULT 'AWAITING_CANDIDATE_SUBMISSION',
    total_cases INT DEFAULT 0,
    verified_cases INT DEFAULT 0,
    waived_cases INT DEFAULT 0,
    failed_cases INT DEFAULT 0,
    pending_cases INT DEFAULT 0,
    target_start_date DATE,
    notes TEXT,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_phw_app_id ON pre_hire_workflows(application_id);
CREATE INDEX IF NOT EXISTS idx_phw_candidate_id ON pre_hire_workflows(candidate_id);
CREATE INDEX IF NOT EXISTS idx_phw_company_id ON pre_hire_workflows(company_id);
CREATE INDEX IF NOT EXISTS idx_phw_offer_id ON pre_hire_workflows(offer_id);
CREATE INDEX IF NOT EXISTS idx_phw_status ON pre_hire_workflows(status);
CREATE INDEX IF NOT EXISTS idx_phw_readiness ON pre_hire_workflows(readiness_status);

-- 3. Pre-Hire Verification Cases
CREATE TABLE IF NOT EXISTS pre_hire_verification_cases (
    id BIGSERIAL PRIMARY KEY,
    workflow_id BIGINT NOT NULL REFERENCES pre_hire_workflows(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    template_id BIGINT REFERENCES pre_hire_requirement_templates(id),
    requirement_key VARCHAR(100) NOT NULL,
    requirement_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_required BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(40) NOT NULL DEFAULT 'AWAITING_CANDIDATE_INFO',
    reviewer_user_id BIGINT REFERENCES users(id),
    reviewer_name VARCHAR(150),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    failure_reason TEXT,
    is_waived BOOLEAN NOT NULL DEFAULT FALSE,
    waiver_reason TEXT,
    waived_by_user_id BIGINT REFERENCES users(id),
    waived_by_name VARCHAR(150),
    waived_at TIMESTAMP WITHOUT TIME ZONE,
    candidate_notes TEXT,
    due_date DATE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_phvc_workflow_id ON pre_hire_verification_cases(workflow_id);
CREATE INDEX IF NOT EXISTS idx_phvc_company_id ON pre_hire_verification_cases(company_id);
CREATE INDEX IF NOT EXISTS idx_phvc_status ON pre_hire_verification_cases(status);
CREATE INDEX IF NOT EXISTS idx_phvc_category ON pre_hire_verification_cases(category);
CREATE INDEX IF NOT EXISTS idx_phvc_mandatory ON pre_hire_verification_cases(is_mandatory);

-- 4. Pre-Hire Evidence Submissions
CREATE TABLE IF NOT EXISTS pre_hire_evidence_submissions (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES pre_hire_verification_cases(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    document_id BIGINT REFERENCES application_documents(id),
    document_name VARCHAR(255),
    document_type VARCHAR(100),
    submission_notes TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_phes_case_id ON pre_hire_evidence_submissions(case_id);
CREATE INDEX IF NOT EXISTS idx_phes_candidate_id ON pre_hire_evidence_submissions(candidate_id);
CREATE INDEX IF NOT EXISTS idx_phes_company_id ON pre_hire_evidence_submissions(company_id);
CREATE INDEX IF NOT EXISTS idx_phes_doc_id ON pre_hire_evidence_submissions(document_id);

-- 5. Final Hiring Confirmations
CREATE TABLE IF NOT EXISTS final_hiring_confirmations (
    id BIGSERIAL PRIMARY KEY,
    workflow_id BIGINT NOT NULL REFERENCES pre_hire_workflows(id),
    application_id BIGINT NOT NULL REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    company_id BIGINT NOT NULL,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id),
    offer_version INT NOT NULL DEFAULT 1,
    confirmed_by_user_id BIGINT NOT NULL REFERENCES users(id),
    confirmed_by_name VARCHAR(150),
    confirmed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmation_notes TEXT,
    idempotency_key VARCHAR(100) UNIQUE,
    downstream_handoff_status VARCHAR(50) DEFAULT 'COMPLETED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_fhc_workflow_id ON final_hiring_confirmations(workflow_id);
CREATE INDEX IF NOT EXISTS idx_fhc_app_id ON final_hiring_confirmations(application_id);
CREATE INDEX IF NOT EXISTS idx_fhc_candidate_id ON final_hiring_confirmations(candidate_id);
CREATE INDEX IF NOT EXISTS idx_fhc_company_id ON final_hiring_confirmations(company_id);
CREATE INDEX IF NOT EXISTS idx_fhc_idempotency_key ON final_hiring_confirmations(idempotency_key);

