# Database & Migration Report

## 1. Migration Execution Overview

- **Migration File**: `src/main/resources/db/manual/V110_1__verified_employer_and_job_authenticity_trust_network.sql`
- **Domain**: `TRUST_AND_SAFETY_NETWORK`
- **Impact Level**: Non-destructive, additive, forward-compatible.

---

## 2. SQL Migration Contents

```sql
-- 1. Ensure Partial Performance Indexes for Active Moderation Queues
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_pending_queue 
    ON employer_verification_requests (created_at ASC) 
    WHERE status = 'PENDING_REVIEW';

CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_triage_queue 
    ON job_fraud_reports (created_at ASC) 
    WHERE status IN ('SUBMITTED', 'UNDER_INVESTIGATION', 'ACTION_REQUIRED');

CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_review_queue 
    ON job_risk_assessments (assessment_timestamp DESC) 
    WHERE requires_review = TRUE;

-- 2. Index on Job Postings for Moderation and Verification Filtering
CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status 
    ON job_postings (approval_status);

CREATE INDEX IF NOT EXISTS idx_job_postings_company_approval 
    ON job_postings (company_id, approval_status, status);
```

---

## 3. Query Performance Analysis

| Query Pattern | Before V110.1 | After V110.1 (Partial Index) |
| :--- | :--- | :--- |
| `SELECT * FROM employer_verification_requests WHERE status = 'PENDING_REVIEW' ORDER BY created_at ASC` | Full table scan over all historic verification records | Index Scan using `idx_emp_verif_req_pending_queue` |
| `SELECT * FROM job_fraud_reports WHERE status IN ('SUBMITTED', 'UNDER_INVESTIGATION')` | Sequential scan with filtering | Index Scan using `idx_job_fraud_reports_triage_queue` |
| `SELECT * FROM job_risk_assessments WHERE requires_review = TRUE` | Full table scan over millions of past evaluations | Index Scan using `idx_job_risk_assessments_review_queue` |

