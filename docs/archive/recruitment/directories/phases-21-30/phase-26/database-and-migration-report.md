# Module 26 — Database and Migration Report

## 1. Migration Strategy and Integrity Commitments

HirrApp strictly adheres to enterprise relational database integrity rules:
* **Port 5432 Preservation**: Operating against the production PostgreSQL instance without downtime.
* **Non-Destructive DDL**: `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`, `CREATE TABLE IF NOT EXISTS`, and `CREATE INDEX IF NOT EXISTS`. Zero drop table or drop column operations.
* **Dual Script Maintenance**:
  * Flyway-ready migration script: `src/main/resources/db/manual/V100_1__offer_delivery_negotiation_and_acceptance.sql`
  * Embedded/test schema script: `src/main/resources/schema.sql` (delimited with `^^^`)

---

## 2. DDL Schema Inventory

```sql
-- 1. Enrich job_offers with candidate interaction, decision, and withdrawal fields
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS candidate_viewed_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS candidate_view_count INT DEFAULT 0;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS accepted_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS decline_reason TEXT;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_reason TEXT;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS extension_reason TEXT;
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS extended_by_user_id BIGINT REFERENCES users(id);

CREATE INDEX IF NOT EXISTS idx_jo_candidate_viewed ON job_offers(candidate_viewed_at);
CREATE INDEX IF NOT EXISTS idx_jo_accepted_at ON job_offers(accepted_at);
CREATE INDEX IF NOT EXISTS idx_jo_withdrawn_at ON job_offers(withdrawn_at);

-- 2. Enrich offer_negotiations with full multi-term compensation fields
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_pay_period VARCHAR(30);
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_variable_compensation NUMERIC(15,2);
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_sign_on_bonus NUMERIC(15,2);
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_proposed_start_date TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS reviewed_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS superseded_offer_id BIGINT REFERENCES job_offers(id);

CREATE INDEX IF NOT EXISTS idx_offer_neg_status ON offer_negotiations(status);
CREATE INDEX IF NOT EXISTS idx_offer_neg_reviewed_by ON offer_negotiations(reviewed_by_user_id);

-- 3. Create offer_delivery_attempts table
CREATE TABLE IF NOT EXISTS offer_delivery_attempts (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    delivery_channel VARCHAR(50) NOT NULL DEFAULT 'EMAIL',
    recipient_email VARCHAR(150) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    provider_message_id VARCHAR(100),
    is_resend BOOLEAN NOT NULL DEFAULT FALSE,
    attempt_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_timestamp TIMESTAMP WITHOUT TIME ZONE,
    error_message TEXT,
    initiated_by_user_id BIGINT NOT NULL REFERENCES users(id)
);

CREATE INDEX IF NOT EXISTS idx_oda_offer_id ON offer_delivery_attempts(offer_id);
CREATE INDEX IF NOT EXISTS idx_oda_company_id ON offer_delivery_attempts(company_id);
CREATE INDEX IF NOT EXISTS idx_oda_candidate_id ON offer_delivery_attempts(candidate_id);
CREATE INDEX IF NOT EXISTS idx_oda_status ON offer_delivery_attempts(status);
CREATE INDEX IF NOT EXISTS idx_oda_attempt_timestamp ON offer_delivery_attempts(attempt_timestamp);
```

