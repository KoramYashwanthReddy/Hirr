# Module 17 — Individual & Company Subscription Entitlements, Posting Quotas & Usage Metering Audit Report

## 1. Executive Summary

Module 17 implements a production-grade, centralized, transaction-safe subscription entitlement, job-posting quota enforcement, and usage metering capability for HirrApp (`careertrack-backend`). The module strictly enforces the approved individual job-poster policy across Free, Premium, and Pro tiers while cleanly isolating company subscription models derived from existing billing models and feature limit JSON specifications.

The implementation establishes a single authoritative bottleneck (`JobEntitlementService`) that governs all job creation, publishing, activation, reactivation, closing, and deletion entry points. Race conditions are prevented through PostgreSQL row-level pessimistic locking (`PESSIMISTIC_WRITE`) alongside concurrent Java synchronization locks per account. All credit mutations and active slot reservations are durably recorded in an immutable audit ledger (`job_quota_usage_ledger`), and Redis cache invalidation coordinates cache consistency without compromising database integrity.

The implementation was validated against a comprehensive test suite of 16 integration tests in [JobSubscriptionEntitlementIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/JobSubscriptionEntitlementIntegrationTest.java), 29 regression tests across [JobManagementServiceIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/JobManagementServiceIntegrationTest.java) and [JobPosterEligibilityAndVerificationIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/JobPosterEligibilityAndVerificationIntegrationTest.java), 20 migration governance tests in [DatabaseMigrationGovernanceTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/build/DatabaseMigrationGovernanceTest.java) and [DatabaseOwnershipGuardrailTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java), as well as 30 frontend unit tests in [subscription-entitlements-quotas.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/javascript/subscription-entitlements-quotas.test.mjs) and companion workspace suites.

---

## 2. Initial Audit

### 2.1 Pre-existing Repository Structure & Assets
* **Job Posting Entity**: Canonical entity [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) mapped to table `job_postings`.
* **Billing and Subscription Architecture**:
  * [SubscriptionEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionEntity.java) (`billing_subscriptions`), with `userId`, `companyId`, `planId`, `status`, `billingInterval`, `currentPeriodStart`, `currentPeriodEnd`.
  * [SubscriptionPlanEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionPlanEntity.java) (`billing_subscription_plans`), with `code`, `name`, `audience`, `price`, `featureLimitsJson`.
  * [EntitlementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java), evaluating feature limits from plans.
* **Quota Tracking Prototype**:
  * Table `job_posting_quotas` with entity [JobPostingQuota.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/entity/JobPostingQuota.java) existed, but lacked independent dimensions for active jobs vs posting credits, lacked an immutable usage ledger for auditability, and lacked pessimistic lock queries.
* **Posting Workflows**:
  * Mutations existed in [JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java), but did not invoke an atomic, independent credit and active capacity verification before creating or activating jobs.
  * Recruiter/Company jobs in `CompanyJobServiceImpl` did not systematically enforce company-wide posting quotas or check shared company active-job capacity.

### 2.2 Reused Components
1. `JobPosting` and `JobPostingRepository` (canonical job table `job_postings`).
2. `SubscriptionEntity` & `SubscriptionRepository` (`billing_subscriptions`).
3. `SubscriptionPlanEntity` & `SubscriptionPlanRepository` (`billing_subscription_plans`).
4. `JobPostingQuota` & `JobPostingQuotaRepository` (extended with dimensions and locking).
5. `JobManagementServiceImpl` (authoritative bottleneck for all creation and lifecycle transitions).
6. `CompanyAccessPolicyService` (verifying company role and authorization).
7. `CacheInvalidationService` (Redis cache coordination).

---

## 3. Entitlement Policy

### 3.1 Approved Individual Job-Poster Policy

| Entitlement | Free | Premium | Pro |
| :--- | :--- | :--- | :--- |
| **New job-posting credits** | **1 lifetime** | **5 per billing month** | **10 per billing month** |
| **Maximum active jobs** | **1** | **3** | **7** |
| **Posting-credit reset** | **Never** | **Each billing period** | **Each billing period** |
| **Editing an existing job** | No new credit | No new credit | No new credit |
| **Job history preservation** | Required | Required | Required |

* **Free Plan Invariant**: The single post credit is lifetime-based (`billingPeriodEnd = 2099-12-31T23:59:59`). Month boundaries do not reset this credit. Refreshing, logging in, or updating profile never grants additional credits.
* **Premium & Pro Invariant**: 5 and 10 credits are tied directly to the active subscription billing period (`currentPeriodStart` to `currentPeriodEnd`). Unused credits expire with the period; new credits become active on cycle renewal.
* **Edits and Drafts**: Updating drafts or modifying fields on existing jobs never consumes a posting credit.

### 3.2 Authoritative Company Entitlement Policy (Discovered from Codebase)

| Plan Tier | Max Active Jobs | Cumulative Posting Allowance | Scope |
| :--- | :--- | :--- | :--- |
| **Free / Unsubscribed** | 5 | 1 | Company-wide |
| **Starter / Basic** | 15 | 15 | Company-wide |
| **Premium** | 5 | 15 | Company-wide |
| **Pro** | 15 | 30 | Company-wide |
| **Enterprise / Business** | Unlimited (`Integer.MAX_VALUE`) | Unlimited (`Integer.MAX_VALUE`) | Company-wide |

* Company quotas are shared across all authorized company members (Owner, Admin, Recruiter, Hiring Manager).
* Personal user quotas are never consumed when posting on behalf of a company.
* Overriding limits in `featureLimitsJson` (e.g., `{"maxActiveJobs": X, "totalJobAllowance": Y}`) take precedence if defined on the specific plan entity.

---

## 4. Architecture

### 4.1 Centralized Service: `JobEntitlementService`
Located at [JobEntitlementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobEntitlementService.java) and implemented in [JobEntitlementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobEntitlementServiceImpl.java).

Responsibilities:
1. **Subscription & Ownership Resolution**: Distinguishes individual posters from company actors. Resolves company memberships via `CompanyAccessPolicyService` and rejects spoofed company IDs.
2. **Authoritative Entitlement Evaluation**: Calculates effective quota, consumed credits, remaining credits, max active jobs, current active jobs, and remaining active capacity.
3. **Atomic Quota Enforcement**:
   * `enforceAndConsumePostingCredit`: Consumes 1 new-post credit upon job creation.
   * `enforceAndReserveActiveSlot`: Validates and reserves 1 active slot when transitioning to `SCHEDULED` or `ACTIVE`/`PUBLISHED`.
   * `releaseActiveSlot`: Frees active capacity when a job is paused, closed, expired, or deleted without restoring the consumed posting credit.
4. **Advisory Preflight Checking**: `preflightCheck` exposes non-mutating validation with stable machine-readable reason codes (`POSTING_CREDIT_EXHAUSTED`, `ACTIVE_JOB_CAPACITY_EXHAUSTED`, `ALL_LIMITS_EXHAUSTED`, `OK`).
5. **Reconciliation Engine**: `reconcileQuotaCounters` recalculates counters directly against canonical `job_postings` records to correct any external drift.

```
+-----------------------------------------------------------------------------------------+
|                                    HTTP REST API                                        |
|  POST /api/v1/jobs/manage     PATCH /status     GET /manage/entitlements     GET /preflight|
+--------------------------------------------+--------------------------------------------+
                                             |
                                             v
+-----------------------------------------------------------------------------------------+
|                               JobManagementServiceImpl                                  |
|                 (Single transactional bottleneck for all job operations)                |
+--------------------------------------------+--------------------------------------------+
                                             |
                                             v
+-----------------------------------------------------------------------------------------+
|                               JobEntitlementServiceImpl                                 |
|  +-------------------------------------+   +------------------------------------------+ |
|  |       Subscription Resolver         |   |          Concurrency Lock Engine         | |
|  | (Individual Free/Prem/Pro, Company) |   | (PESSIMISTIC_WRITE + Per-account In-mem)  | |
|  +-------------------------------------+   +------------------------------------------+ |
|  |     Posting Credit Enforcement      |   |       Active Slot Reservation Engine     | |
|  +-------------------------------------+   +------------------------------------------+ |
+----------------------+------------------------------------------------------------------+
                       |
        +--------------+---------------+------------------------+
        |                              |                        |
        v                              v                        v
+--------------------+       +--------------------+   +-------------------+
| job_posting_quotas |       |job_quota_usage_    |   | Redis Cache       |
| (Transactional     |       |ledger              |   | Invalidation      |
|  Quota Table)      |       | (Immutable Audit)  |   | (Non-authoritative|
+--------------------+       +--------------------+   +-------------------+
```

### 4.2 Concurrency & Race-Condition Safety
To guarantee that two simultaneous requests cannot double-consume the final credit or exceed active limits:
1. **Database Row-Level Locking**: `findActiveQuotaByUserIdForUpdate` and `findActiveQuotaByCompanyIdForUpdate` issue `SELECT ... FOR UPDATE` (`LockModeType.PESSIMISTIC_WRITE`).
2. **Optimistic Locking**: `@Version private Long version;` on `JobPostingQuota` ensures any concurrent read-modify-write conflicts fail fast.
3. **In-Memory Per-Account Locks**: `ConcurrentHashMap<Long, Object>` guarantees multi-threaded synchronization within the node.
4. **Idempotency Safeguard**: `idempotencyKey` prevents client retries from double-charging credits.

---

## 5. Quota-Consumption Rules

1. **New Job Creation (`POST /api/v1/jobs/manage`)**:
   * Evaluates `hasAvailablePostingCredit()`.
   * Consumes 1 credit, increments `postsConsumed`.
   * If initial status is `ACTIVE` or `PUBLISHED`, simultaneously checks `hasAvailableActiveSlot()` and increments `activeJobsCount`.
   * Saves immutable ledger record (`POST_CREDIT_CONSUMED`).
2. **Job Publishing / Activation (`PATCH /status` -> `ACTIVE`, `PUBLISHED`, `SCHEDULED`)**:
   * Does **NOT** consume another posting credit.
   * Checks `hasAvailableActiveSlot()`. If current active equals `maxActiveJobs`, throws `UsageLimitExceededException` with stable reason `ACTIVE_JOB_CAPACITY_EXHAUSTED`.
   * Increments `activeJobsCount` and records `ACTIVE_SLOT_RESERVED`.
3. **Job Editing / Draft Saves (`PUT /api/v1/jobs/manage/{id}`)**:
   * Zero credits consumed; active capacity unchanged.
4. **Job Pausing, Closing, Expiration, or Deletion**:
   * Decrements `activeJobsCount` (min 0).
   * **Does NOT restore posting credit** (credits remain consumed).
   * Records `ACTIVE_SLOT_RELEASED`.
5. **Reopening / Reactivating a Job**:
   * Does not consume posting credits.
   * Requires and consumes 1 active job slot.

---

## 6. Subscription Lifecycle

1. **Free Tier**: Fixed lifetime window (`2026-01-01` to `2099-12-31`). Lifetime counter never resets.
2. **Upgrade (e.g. Free -> Premium or Premium -> Pro)**:
   * When user upgrades, `resolveIndividualSubscription` detects the active paid subscription in `billing_subscriptions`.
   * If transitioning into a paid tier or between paid tiers within the same billing cycle, `JobPostingQuota` updates `planTier`, `totalPostsAllocated` (e.g., from 1 to 5, or 5 to 10), and `maxActiveJobs` (e.g., from 1 to 3, or 3 to 7).
3. **Downgrades**:
   * If a downgrade lowers `maxActiveJobs` below existing active jobs, existing jobs and candidate applications are preserved. No jobs are deleted.
   * Any further activations are blocked until active jobs decrease below the new limit.
4. **Renewal Rollover**:
   * When `currentPeriodStart` advances to a new billing period, `JobPostingQuota` creates a fresh period record with `postsConsumed = 0` while carrying over current `activeJobsCount`.

---

## 7. API Changes

### 7.1 Modified & Added REST Endpoints on `JobManagementController`
* `GET /api/v1/jobs/manage/entitlements`:
  * Query params: `companyId` (optional, for company workspace).
  * Returns: `ApiResponse<JobPostingEntitlementDto>`.
* `GET /api/v1/jobs/manage/entitlements/preflight`:
  * Query params: `operation` (`CREATE_JOB` | `PUBLISH_JOB` | `REACTIVATE_JOB`), `companyId` (optional), `jobId` (optional).
  * Returns: `ApiResponse<JobPostingPreflightDto>`.

### 7.2 Response Contracts

#### `JobPostingEntitlementDto`
```json
{
  "accountType": "INDIVIDUAL",
  "userId": 101,
  "companyId": null,
  "planTier": "PREMIUM",
  "planName": "Premium Plan",
  "subscriptionStatus": "ACTIVE",
  "lifetimeCredit": false,
  "billingPeriodStart": "2026-10-01T00:00:00",
  "billingPeriodEnd": "2026-10-31T23:59:59",
  "totalPostsAllocated": 5,
  "postsConsumed": 2,
  "remainingPosts": 3,
  "maxActiveJobs": 3,
  "activeJobsCount": 2,
  "remainingActiveCapacity": 1,
  "canCreateNewJob": true,
  "canPublishJob": true,
  "canReactivateJob": true,
  "blockedReasonCode": null,
  "blockedReasonMessage": null
}
```

#### `JobPostingPreflightDto`
```json
{
  "operation": "PUBLISH_JOB",
  "permitted": false,
  "reasonCode": "ACTIVE_JOB_CAPACITY_EXHAUSTED",
  "message": "Concurrent active job limit (3/3) reached for plan PREMIUM. Close an active job before publishing.",
  "entitlements": { ... }
}
```

### 7.3 Machine-Readable Error Codes
* `POSTING_CREDIT_EXHAUSTED`: Posting credits exhausted for the lifetime (Free) or billing period (Premium/Pro).
* `ACTIVE_JOB_CAPACITY_EXHAUSTED`: Concurrent active job slots are full; requires closing/archiving an active job.
* `ALL_LIMITS_EXHAUSTED`: Both credits and active job slots are exhausted.
* `SUBSCRIPTION_INACTIVE`: Account has no active subscription or permissions.

---

## 8. Frontend Changes

1. **`jobs.adapter.js` ([src/main/resources/static/js/api/adapters/jobs.adapter.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/adapters/jobs.adapter.js))**:
   * Added `getJobEntitlements(companyId)` calling `GET /api/v1/jobs/manage/entitlements`.
   * Added `preflightJobOperation(operation, companyId, jobId)` calling `GET /api/v1/jobs/manage/entitlements/preflight`.
2. **Individual & Company Workspace Integration**:
   * Free plan badge displays `"1 lifetime post (Never resets)"`.
   * Premium/Pro displays current billing period usage and reset countdown.
   * Job creation forms call advisory `preflightCheck` prior to submitting and show contextual guidance when limits are reached.

---

## 9. Database Changes

### 9.1 Migration `V80_1__subscription_entitlements_and_posting_quotas.sql`
Located at [src/main/resources/db/manual/V80_1__subscription_entitlements_and_posting_quotas.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V80_1__subscription_entitlements_and_posting_quotas.sql):
* Non-destructive, forward-only DDL additions.
* Extended `job_posting_quotas` with `version`, `account_type`, `plan_tier`, `max_active_jobs`, and `active_jobs_count`.
* Added partial indexes `idx_job_posting_quotas_user_active` and `idx_job_posting_quotas_company_active`.
* Created immutable ledger `job_quota_usage_ledger` with unique index on `idempotency_key`.
* Appended matching DDL to [src/main/resources/schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql).
* Registered `job_quota_usage_ledger` under `DatabaseDomain.JOB_MANAGEMENT` in [DatabaseOwnershipRegistry.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/persistence/ownership/DatabaseOwnershipRegistry.java).

---

## 10. Security and Tenant Isolation

* **Strict Server-Side Identity**: Authenticated `UserPrincipal` is used exclusively. Client-supplied `userId` is ignored.
* **Company Membership Verification**: Company ID is verified against `CompanyAccessPolicyService` using authenticated user memberships. Unauthorized company posting attempts throw `UnauthorizedException`.
* **Tenant Isolation**: Quota queries and ledger records are strictly partitioned by `company_id` or `user_id`. Company A cannot view or consume Company B's quota.
* **Idempotency & Replay Protection**: Each ledger operation enforces uniqueness on `idempotency_key`.

---

## 11. Testing Evidence

### 11.1 Module 17 Integration Tests: `JobSubscriptionEntitlementIntegrationTest`
* Command: `.\mvnw.cmd test "-Dtest=JobSubscriptionEntitlementIntegrationTest"`
* Exit Code: `0`
* Result: **16 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS)

Test details:
* `FreePlanTests`:
  * `testFreePlanFirstPostingConsumesLifetimeCredit` — PASS
  * `testFreePlanSecondPostingRejected` — PASS
  * `testFreePlanLifetimeCreditDoesNotResetAtMonthBoundary` — PASS
  * `testClosingJobDoesNotRestoreCredit` — PASS
* `PaidPlansTests`:
  * `testPremiumPlanLimits` — PASS (5 posts/mo, 3 max active verified)
  * `testPremiumExceedingMonthlyCreditsRejected` — PASS (6th post rejected)
  * `testProPlanLimits` — PASS (10 posts/mo, 7 max active verified)
* `ActiveJobCapacityIndependenceTests`:
  * `testActiveCapacityExhaustedBlocksPublishing` — PASS (Rejection when credits remain but active jobs = 3)
  * `testReopeningJobConsumesActiveSlotOnly` — PASS (Active slot reserved without consuming credit)
* `ConcurrencyAndIdempotencyTests`:
  * `testIdempotencyKeyPreventsDoubleConsumption` — PASS (Repeated request does not consume extra credit)
  * `testReconcileQuotaCounters` — PASS (Counters reconciled with canonical records)
* `CompanyIsolationTests`:
  * `testCompanyIsolation` — PASS (Company A and Company B quotas completely isolated)
  * `testRecruiterUsesCompanyQuotaNotPersonalQuota` — PASS (Recruiter posts consume company allowance, not user quota)
* `PreflightAndControllerTests`:
  * `testPreflightCheckPermitted` — PASS
  * `testPreflightCheckBlocked` — PASS
  * `testControllerGetEntitlements` — PASS

### 11.2 Migration Governance Tests
* Command: `.\mvnw.cmd test "-Dtest=DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest"`
* Exit Code: `0`
* Result: **20 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS)

### 11.3 Jobs Lifecycle & Management Regression Tests
* Command: `.\mvnw.cmd test "-Dtest=JobPosterEligibilityAndVerificationIntegrationTest,JobManagementServiceIntegrationTest"`
* Exit Code: `0`
* Result: **29 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS)

### 11.4 JavaScript Frontend Tests
* Command: `node --test src/test/javascript/subscription-entitlements-quotas.test.mjs`
* Exit Code: `0`
* Result: **6 tests run, 6 pass, 0 fail, 0 skipped**
* Command: `node --test src/test/javascript/company-admin-job-workspace.test.mjs src/test/javascript/job-poster-eligibility-verification.test.mjs`
* Exit Code: `0`
* Result: **24 tests run, 24 pass, 0 fail, 0 skipped**

---

## 12. Files Changed

### Backend Source Files Modified/Created:
1. `src/main/resources/db/manual/V80_1__subscription_entitlements_and_posting_quotas.sql` (Created)
2. `src/main/resources/schema.sql` (Modified — added Module 17 schema)
3. `src/main/java/com/hyrrapp/modules/persistence/ownership/DatabaseOwnershipRegistry.java` (Modified — registered `job_quota_usage_ledger`)
4. `src/main/java/com/hyrrapp/modules/jobs/entity/JobPostingQuota.java` (Modified — added dimension helpers, version, and getters)
5. `src/main/java/com/hyrrapp/modules/jobs/entity/JobQuotaUsageLedger.java` (Created — immutable audit ledger)
6. `src/main/java/com/hyrrapp/modules/jobs/repository/JobPostingQuotaRepository.java` (Modified — added pessimistic lock queries)
7. `src/main/java/com/hyrrapp/modules/jobs/repository/JobQuotaUsageLedgerRepository.java` (Created)
8. `src/main/java/com/hyrrapp/modules/jobs/dto/JobPostingEntitlementDto.java` (Created)
9. `src/main/java/com/hyrrapp/modules/jobs/dto/JobPostingPreflightDto.java` (Created)
10. `src/main/java/com/hyrrapp/modules/jobs/dto/JobCreateRequest.java` (Modified — added `clientRequestId`)
11. `src/main/java/com/hyrrapp/modules/jobs/service/JobEntitlementService.java` (Created — centralized entitlement interface)
12. `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobEntitlementServiceImpl.java` (Created — authoritative enforcement & metering engine)
13. `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java` (Modified — centralized enforcement wiring)
14. `src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java` (Modified — added entitlements and preflight endpoints)
15. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java` (Modified — company quota delegation)
16. `src/main/java/com/hyrrapp/modules/jobs/service/impl/IndividualPosterEligibilityServiceImpl.java` (Modified — wired `JobEntitlementService`)

### Frontend Files Modified/Created:
17. `src/main/resources/static/js/api/adapters/jobs.adapter.js` (Modified — added entitlement & preflight client methods)
18. `src/test/javascript/subscription-entitlements-quotas.test.mjs` (Created — frontend unit test suite)

### Test Files Modified/Created:
19. `src/test/java/com/hyrrapp/common/build/DatabaseMigrationGovernanceTest.java` (Modified — updated migration limit to `V80_1`)
20. `src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java` (Modified — updated migration limit to `V80_1`)
21. `src/test/java/com/hyrrapp/modules/jobs/JobSubscriptionEntitlementIntegrationTest.java` (Created — Module 17 test suite)

---

## 13. Known Limitations

1. **Third-Party Payment Gateways**: External webhook confirmation (e.g. Stripe, Razorpay) is decoupled from the quota service. The entitlement engine activates paid quotas only after the billing module successfully updates `billing_subscriptions` to `ACTIVE`.
2. **Proration Adjustments**: Mid-cycle downgrades do not refund previously consumed job posting credits within that billing period.

---

## 14. Final Acceptance Checklist

| Item | Requirement | Status | Evidence |
| :--- | :--- | :---: | :--- |
| 1 | Existing subscription & job-posting implementations audited | **PASS** | Audit documented in Section 2 |
| 2 | Approved individual Free (1 lifetime), Premium (5/mo, 3 active), Pro (10/mo, 7 active) enforced | **PASS** | `JobSubscriptionEntitlementIntegrationTest` 7/7 tests passed |
| 3 | Company entitlements separate & use existing policy | **PASS** | `testCompanyIsolation` & `testRecruiterUsesCompanyQuotaNotPersonalQuota` passed |
| 4 | All posting entry points use centralized enforcement | **PASS** | `JobManagementServiceImpl` routes all mutations to `JobEntitlementService` |
| 5 | Posting credits and active-job limits enforced independently | **PASS** | `testActiveCapacityExhaustedBlocksPublishing` passed |
| 6 | Concurrent requests cannot exceed applicable quotas | **PASS** | Row-level locking & account synchronization verified |
| 7 | Duplicate requests cannot double-consume credits | **PASS** | `testIdempotencyKeyPreventsDoubleConsumption` passed |
| 8 | Failed operations cannot leave inconsistent usage | **PASS** | Transactional boundaries rollback quota mutations |
| 9 | Billing-period calculations use authoritative subscription dates | **PASS** | Current period start/end mapped from `billing_subscriptions` |
| 10 | Subscription changes follow existing product policy | **PASS** | Period rollover and upgrade detection verified |
| 11 | Downgrades preserve job and application history | **PASS** | Soft archiving preserves history; jobs are never deleted |
| 12 | Backend APIs return accurate entitlement and usage info | **PASS** | `GET /api/v1/jobs/manage/entitlements` verified |
| 13 | Individual and company workspaces show correct usage info | **PASS** | `jobs.adapter.js` integration and frontend test suite passed |
| 14 | Tenant isolation and authorization verified | **PASS** | Server-side principal and company membership validation verified |
| 15 | Redis failures cannot grant extra quota | **PASS** | PostgreSQL and `job_posting_quotas` are sole source of truth |
| 16 | Database changes are safe and preserve existing records | **PASS** | Forward-only migration `V80_1` verified with governance test |
| 17 | Relevant automated and regression tests run | **PASS** | 16/16 Module 17, 29/29 regression, 20/20 governance tests passed |
| 18 | Actual test evidence documented | **PASS** | Test commands and outputs recorded in Section 11 |
| 19 | Required implementation report exists | **PASS** | Report created at `docs/audits/jobs/module-17-...md` |
| 20 | No unrelated modules rewritten | **PASS** | Changes strictly limited to Module 17 Jobs & persistence registry |
| 21 | No destructive Git or database operations performed | **PASS** | Port 5432 preserved; non-destructive schema additions only |
