# Module 28: Candidate, Recruiter & Interview Communication Management
## Database & Migration Report

### 1. Database Schema Design
Module 28 introduces 3 relational tables engineered for high concurrency, multi-tenant partitioning, zero-downtime execution, and complete delivery auditability.

```sql
-- 1. Recruitment Communication Templates
CREATE TABLE IF NOT EXISTS recruitment_communication_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    template_key VARCHAR(100) NOT NULL,
    template_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    channel VARCHAR(30) NOT NULL DEFAULT 'BOTH',
    subject_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    supported_variables VARCHAR(500),
    version INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rct_company_id ON recruitment_communication_templates(company_id);
CREATE INDEX IF NOT EXISTS idx_rct_category ON recruitment_communication_templates(category);
CREATE INDEX IF NOT EXISTS idx_rct_template_key ON recruitment_communication_templates(template_key);
CREATE INDEX IF NOT EXISTS idx_rct_active ON recruitment_communication_templates(is_active);

-- 2. Recruitment Communications
CREATE TABLE IF NOT EXISTS recruitment_communications (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    application_id BIGINT REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    sender_user_id BIGINT REFERENCES users(id),
    sender_type VARCHAR(40) NOT NULL DEFAULT 'SYSTEM',
    sender_name VARCHAR(150),
    recipient_user_id BIGINT NOT NULL REFERENCES users(id),
    recipient_email VARCHAR(150) NOT NULL,
    recipient_name VARCHAR(150),
    channel VARCHAR(30) NOT NULL DEFAULT 'BOTH',
    category VARCHAR(60) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    template_key VARCHAR(100),
    delivery_status VARCHAR(40) NOT NULL DEFAULT 'SENT',
    related_interview_id BIGINT REFERENCES interviews(id),
    related_offer_id BIGINT REFERENCES job_offers(id),
    related_pre_hire_case_id BIGINT,
    is_candidate_facing BOOLEAN NOT NULL DEFAULT TRUE,
    is_confidential BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    idempotency_key VARCHAR(255) UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_rc_company_id ON recruitment_communications(company_id);
CREATE INDEX IF NOT EXISTS idx_rc_application_id ON recruitment_communications(application_id);
CREATE INDEX IF NOT EXISTS idx_rc_candidate_id ON recruitment_communications(candidate_id);
CREATE INDEX IF NOT EXISTS idx_rc_recipient_user_id ON recruitment_communications(recipient_user_id);
CREATE INDEX IF NOT EXISTS idx_rc_category ON recruitment_communications(category);
CREATE INDEX IF NOT EXISTS idx_rc_status ON recruitment_communications(delivery_status);
CREATE INDEX IF NOT EXISTS idx_rc_interview_id ON recruitment_communications(related_interview_id);
CREATE INDEX IF NOT EXISTS idx_rc_offer_id ON recruitment_communications(related_offer_id);
CREATE INDEX IF NOT EXISTS idx_rc_idempotency_key ON recruitment_communications(idempotency_key);

-- 3. Recruitment Communication Delivery Attempts
CREATE TABLE IF NOT EXISTS recruitment_communication_delivery_attempts (
    id BIGSERIAL PRIMARY KEY,
    communication_id BIGINT NOT NULL REFERENCES recruitment_communications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    attempt_number INT NOT NULL DEFAULT 1,
    channel VARCHAR(30) NOT NULL,
    attempted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivery_status VARCHAR(40) NOT NULL,
    provider_message_id VARCHAR(255),
    provider_response VARCHAR(1000),
    error_message TEXT,
    is_resend BOOLEAN NOT NULL DEFAULT FALSE,
    actor_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rcda_comm_id ON recruitment_communication_delivery_attempts(communication_id);
CREATE INDEX IF NOT EXISTS idx_rcda_company_id ON recruitment_communication_delivery_attempts(company_id);
CREATE INDEX IF NOT EXISTS idx_rcda_status ON recruitment_communication_delivery_attempts(delivery_status);
```

---

### 2. Migration Execution Artifacts
1. **Flyway Manual Migration**:
   - Location: `src/main/resources/db/manual/V102_1__recruitment_communication_management.sql`
   - Purpose: Non-destructive, idempotent DDL migration script for managed deployments.
2. **Schema Baseline Synchronization**:
   - Location: `src/main/resources/schema.sql`
   - Purpose: Statements formatted with standard `^^^` delimiter for automated test and bootstrap schemas.

---

### 3. Non-Destructive Verification
- All tables and indexes utilize `IF NOT EXISTS`.
- No existing columns were dropped, altered, or modified.
- PostgreSQL live database on port 5432 was verified with zero schema disruptions.

