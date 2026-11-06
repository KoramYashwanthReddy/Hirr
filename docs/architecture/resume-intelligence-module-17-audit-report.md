# HirrApp Enterprise Resume Intelligence Subsystem
## Module 17 — Subscription Entitlements, Parsing Quotas & Usage Accounting
### Repository Audit & Architecture Assessment Report

**Audit Date:** 2026-11-06  
**Auditor:** Senior Java Architect & Subscription Entitlements Engineer  
**Status:** AUDIT COMPLETE — PROCEEDING TO IMPLEMENTATION  

---

### 1. Existing Subscription Source of Truth

HirrApp possesses an enterprise-grade subscription subsystem located in `com.hyrrapp.modules.billing`:
- **Authoritative Subscription Entity:** `com.hyrrapp.modules.billing.entity.SubscriptionEntity` (mapped to `billing_subscriptions`).
- **Subscription Lifecycle Statuses:** `SubscriptionStatus` (`ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, `IN_GRACE_PERIOD`, `PAST_DUE`, `CANCELED`, `EXPIRED`, `UNPAID`).
- **Billing Account Relationship:** `BillingAccountEntity` (mapped to `billing_accounts`) with `userId` for candidate accounts (`PlanAudience.INDIVIDUAL_USER`) and `companyId` for organizational accounts (`PlanAudience.COMPANY`).
- **Subscription Periods:** `currentPeriodStart` and `currentPeriodEnd` (timestamps defining the authoritative billing window).
- **Concurrency Control:** `SubscriptionRepository` provides `@Lock(LockModeType.PESSIMISTIC_WRITE) findActiveByUserIdForUpdate(Long userId)` for row-level concurrency protection.

---

### 2. Existing Plan & Entitlement Architecture

- **Plan Entity:** `SubscriptionPlanEntity` (mapped to `billing_subscription_plans`) with `audience` (`PlanAudience.INDIVIDUAL_USER` vs `COMPANY`), `code`, `name`, `featureLimitsJson`, and `featuresJson`.
- **Plan Limits Value Object:** `PlanLimits` (`com.hyrrapp.modules.billing.domain.model.PlanLimits`) parsing JSON-based quotas for tiered plans (Free, Starter, Pro, Enterprise).
- **Entitlement Service:** `EntitlementEvaluationService` (`com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService`) and `EntitlementService` (`com.hyrrapp.modules.billing.service.EntitlementService`).
- **Existing Feature Key:**
  - Feature Code: `RESUME_PARSING`
  - Metric Key: `resume_parses`
  - Audience: `PlanAudience.INDIVIDUAL_USER`
  - Category: `EntitlementCategory.AI_AUTOMATION`
  - Description: *"PDF parsing and automated profile pre-population"*

---

### 3. Existing Quota & Reservation Semantics

- **Quota Policy Entity:** `QuotaPolicyEntity` (`billing_quota_policies`):
  - Metric key: `resume_parses`
  - Enforcement mode: `QuotaEnforcementMode.RESERVATION` / `HARD_BLOCK`
  - Period: `MONTHLY`
- **Quota Reservation Entity:** `QuotaReservationEntity` (`billing_quota_reservations`):
  - Tracks reservations with `reservation_key`, `billing_account_id`, `metric_key`, `reserved_quantity`, `expires_at`, and status (`RESERVED`, `COMMITTED`, `RELEASED`, `EXPIRED`).
- **Usage Record Entity:** `UsageRecordEntity` (`billing_usage_records`):
  - Immutable usage ledger tracking `quantity`, `event_timestamp`, `idempotency_key`, `billing_period_start`, `billing_period_end`, and `status` (`RECORDED`, `REVERSED`).

---

### 4. Resume Processing Entry Points (Module 14 Integration)

- **Controller Entry Point:** `CandidateResumeController`:
  - `POST /api/v1/candidates/me/resumes/{id}/processing-jobs`
  - `POST /api/v1/candidates/me/resumes/{id}/start-processing`
- **Service Entry Point:** `ResumeProcessingJobServiceImpl.createOrGetJob(principal, documentId, workflowType)`:
  - Validates document ownership and malware scan status.
  - Resolves `ResumeVersion`.
  - Checks if an active job already exists (`QUEUED`, `RUNNING`, `RETRY_WAIT`).
  - Creates and enqueues `ResumeProcessingJobEntity`.
- **Retry Entry Point:** `ResumeProcessingJobServiceImpl.retryJob(principal, jobId)`:
  - Retries an existing failed job without generating a new billing operation.

---

### 5. Identified Gaps & Required Module 17 Components

1. **Pre-Processing Entitlement Gate:**
   `ResumeProcessingJobServiceImpl.createOrGetJob()` currently does not check candidate subscription entitlement or reserve quota before creating a job. Module 17 will introduce an atomic reservation check at this gate.
2. **Quota Reservation & Settlement Lifecycle:**
   - On job creation: Reserve 1 unit (`RESERVED`) using `idempotencyKey = "parse_doc_" + documentId + "_ver_" + versionNumber`.
   - On job completion (`ProcessingJobStatus.COMPLETED`): Commit reservation to `CONSUMED` / `COMMITTED` in usage ledger.
   - On terminal job failure (`ProcessingJobStatus.FAILED` / `CANCELLED`): Release reservation (`RELEASED`) and restore available quota.
   - On retry (`retryJob`): Re-attach to the existing reservation without double-charging.
3. **Dedicated Resume Parsing Quota Ledger & Audit Schema:**
   To provide maximum auditability and zero risk to existing generic billing tables, add `resume_parsing_quota_ledgers` and `resume_parsing_usage_history` tracking user ID, document ID, version ID, job key, reservation status, consumed count, and reset cycles.
4. **Dedicated REST APIs for Resume Parsing Entitlement:**
   - `GET /api/v1/resume-parsing/entitlement`: Current plan, quota limit, consumed, reserved, remaining, period reset date.
   - `GET /api/v1/resume-parsing/usage`: Usage summary metrics.
   - `GET /api/v1/resume-parsing/usage/history`: Paginated audit log of parsing operations.
   - `GET /api/v1/resume-parsing/usage/{usageId}`: Detail of single parsing usage operation.
5. **Dedicated 4-File Frontend UI Suite:**
   In `frontend/app/user/resume-parsing-quota/`:
   - `resume-parsing-quota.api.js`
   - `resume-parsing-quota.html`
   - `resume-parsing-quota.css`
   - `resume-parsing-quota.js`
   Integrated into `frontend/app/user/resume-upload/resume-upload.html` and `resume-upload.js` with live quota meters and disabled upload/parse actions when quota is exhausted.

---

### 6. Concurrency & Security Strategy

- **Pessimistic Locking:** Acquire row lock on user subscription / quota ledger record during reservation to prevent race conditions when remaining quota = 1.
- **Idempotency Constraint:** Unique constraint on `(user_id, document_id, version_id)` prevents concurrent duplicate reservations for the same version.
- **Zero Client Trust:** Quotas and subscription plans are derived strictly from authenticated `UserPrincipal` on the backend.

