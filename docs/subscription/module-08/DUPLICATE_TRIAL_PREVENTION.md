# Module 08 — Durable Duplicate-Trial Prevention

## 1. Problem Statement

Trial abuse occurs when users attempt to claim multiple free trials by:
1. Creating rapid, concurrent requests to exploit race conditions in application-level checks.
2. Canceling a trial and immediately requesting another.
3. Adding new recruiter accounts to an existing company to restart company-level trials.
4. Exploiting distributed application instances where local cache flags are out of sync.

---

## 2. Multi-Layered Defense Architecture

HirrApp enforces duplicate prevention across three decoupled boundaries:

```
+-------------------------------------------------------------------+
| Boundary 1: Application-Level Pre-Flight Eligibility Evaluation   |
| - Pre-checks trialHistoryRepository.existsByUserId/CompanyId      |
| - Fast-fails with user-friendly error response                    |
+-------------------------------------------------------------------+
                                 | Passes
                                 v
+-------------------------------------------------------------------+
| Boundary 2: Authoritative Database Transaction Boundary           |
| - Subscription creation and trial history creation in one atomic  |
|   transaction (@Transactional)                                    |
+-------------------------------------------------------------------+
                                 | Persists
                                 v
+-------------------------------------------------------------------+
| Boundary 3: Durable Database-Level Unique Constraints             |
| - uq_trial_history_user on billing_trial_history (user_id)        |
| - uq_trial_history_company on billing_trial_history (company_id)  |
| - Catches concurrent race conditions with DataIntegrityViolation  |
| - Maps to DuplicateTrialException                                 |
+-------------------------------------------------------------------+
```

---

## 3. Persistent History Retention

Trial eligibility records are stored in `billing_trial_history`:

```sql
CREATE TABLE IF NOT EXISTS billing_trial_history (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT,
    user_id BIGINT,
    company_id BIGINT,
    subscription_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    trial_start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    trial_end_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    converted_at TIMESTAMP WITHOUT TIME ZONE,
    converted_transaction_id VARCHAR(100),
    expired_at TIMESTAMP WITHOUT TIME ZONE,
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_trial_history_user UNIQUE (user_id),
    CONSTRAINT uq_trial_history_company UNIQUE (company_id)
)^^^
```

### Invariants:
1. **Never Erased on Cancellation or Expiry:** When a trial is canceled or expires, its `status` transitions to `CANCELED` or `EXPIRED`, but the row remains in `billing_trial_history`.
2. **Partial Uniqueness:** The constraint `uq_trial_history_user` prevents any user from possessing more than one trial record over their account lifetime.
3. **Company Membership Isolation:** `uq_trial_history_company` prevents any member of a company from claiming a second trial for that organization.
