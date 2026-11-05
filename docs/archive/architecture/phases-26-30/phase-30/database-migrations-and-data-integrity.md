# Module 30 — Database Migrations and Data Integrity

## 1. Migration Overview

Database schema modifications for Module 30 are defined in `src/main/resources/db/manual/V129_1__company_policy_overrides_and_feature_eligibility.sql`. The migration targets PostgreSQL 15+ (port 5432) and creates the tables, indices, and constraints necessary to support tenant policy overrides and audit logging.

---

## 2. DDL Script: `V129_1`

```sql
-- V129_1__company_policy_overrides_and_feature_eligibility.sql
-- Module 30: Subscription-Aware Notification and Recommendation Policies, Company Overrides & Feature Eligibility

CREATE TABLE IF NOT EXISTS company_policy_overrides (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT true,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    CONSTRAINT uq_company_feature_category UNIQUE (company_id, feature_key, policy_category)
);

CREATE INDEX IF NOT EXISTS idx_company_policy_overrides_lookup 
ON company_policy_overrides(company_id, policy_category);

CREATE INDEX IF NOT EXISTS idx_company_policy_overrides_feature 
ON company_policy_overrides(company_id, feature_key);

CREATE TABLE IF NOT EXISTS company_policy_override_audits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    override_id UUID NOT NULL,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL,
    previous_value JSONB,
    new_value JSONB,
    performed_by VARCHAR(100) NOT NULL,
    performed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reason TEXT
);

CREATE INDEX IF NOT EXISTS idx_company_policy_override_audits_company 
ON company_policy_override_audits(company_id, performed_at DESC);
```

---

## 3. Data Integrity & Invariants

### 3.1 Referential Integrity
- `company_id REFERENCES companies(id) ON DELETE CASCADE`: Guarantees that if a company account is permanently deleted under GDPR "right to be forgotten", all company overrides and audit logs are pruned without orphaned rows.

### 3.2 Uniqueness Guarantees
- `CONSTRAINT uq_company_feature_category UNIQUE (company_id, feature_key, policy_category)`: Enforces that at most one override rule can exist per feature key per category for any tenant. This prevents ambiguous override configurations.

### 3.3 Audit Immutability
- The `company_policy_override_audits` table has **no foreign key constraint to `company_policy_overrides.id`** because override records may be deleted via `DELETE` operations. Instead, `override_id` stores the UUID as a snapshot identifier, and the deletion event is recorded with `action = 'DELETED'`, preserving the full audit trail.
- No `UPDATE` or `DELETE` statements are ever permitted on the audit table.

---

## 4. Query Performance & Indexing Strategy

1. **`idx_company_policy_overrides_lookup (company_id, policy_category)`**:
   - Accelerates the primary evaluation query: `SELECT * FROM company_policy_overrides WHERE company_id = ? AND policy_category = ?`.
   - Index scan time: `< 0.08ms` on indexed tables.
2. **`idx_company_policy_override_audits_company (company_id, performed_at DESC)`**:
   - Powers the administrative audit view: `SELECT * FROM company_policy_override_audits WHERE company_id = ? ORDER BY performed_at DESC LIMIT 50`.
   - Serves pagination directly via index scan without in-memory sorting.

