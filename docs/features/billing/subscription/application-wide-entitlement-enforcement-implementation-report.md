# MODULE 58: APPLICATION-WIDE ENTITLEMENT ENFORCEMENT & DYNAMIC FEATURE GATING — IMPLEMENTATION REPORT

**Status**: **PASS**  
**Roadmap Position**: Module 58 of 60 (Preceded by Module 56: Feature Catalog, Module 57: Dynamic Plan Builder; Succeeded by Module 59: Audit & Propagation, Module 60: Diagnostics & Certification)  
**Author**: Principal Java Backend Architect, Spring Boot Engineer, Application Security Specialist, Enterprise QA  
**Date**: October 30, 2026  

---

## 1. Executive Summary

Module 58 establishes a centralized, high-throughput, concurrency-safe, application-wide subscription entitlement enforcement system for **HirrApp**.

Prior to Module 58, new features introduced in earlier modules maintained individual hardcoded checks or isolated subscription policies. Module 58 interconnects the canonical feature catalog (`billing_feature_catalog` from Module 56) and Super Admin dynamic plan builder configurations (`billing_plan_capabilities` and `billing_subscription_plans.feature_limits_json` from Module 57) directly into the core runtime pipelines across HirrApp.

Crucially, **Module 58 enforces subscription entitlements across existing eligible application features**—not merely newly introduced premium features—guaranteeing deterministic subscription enforcement, strict multi-tenant isolation, separation of cumulative vs. concurrent quotas, and non-bypassable protection for mandatory platform security controls.

---

## 2. Architecture & Enforcement Hierarchy

Entitlement evaluation executes through an authoritative 4-tier authorization architecture:

```
+-----------------------------------------------------------------------------------+
|                            Incoming Request / Operation                           |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| TIER 1: Identity Authentication & Account Status                                   |
| - Verifies authenticated principal via SecurityContext                            |
| - Checks user account is enabled, active, not soft-deleted                        |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| TIER 2: Role-Based Access Control (RBAC)                                          |
| - Validates global platform role (USER, ADMIN, SUPER_ADMIN)                       |
| - Validates company role for organization features (RECRUITER, HIRING_MGR, etc.)  |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| TIER 3: Resource Authorization & Multi-Tenant Isolation                           |
| - Enforces active CompanyMember binding for COMPANY audience features             |
| - Rejects cross-tenant access attempts immediately with ACCESS_DENIED             |
| - Enforces individual resource ownership for OWN_PROFILE features                 |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| TIER 4: Dynamic Subscription Entitlement & Quota Enforcement                     |
| 1. Mandatory Invariant Check: platform.auth.basic & platform.auth.mfa are ALWAYS  |
|    granted and cannot be restricted even under expired/canceled subscriptions      |
| 2. Platform Status Check: DEPRECATED / DISABLED features blocked platform-wide    |
| 3. Dependency Check: Verifies all prerequisite features in dependencies_json      |
| 4. Subscription State Policy: Enforces grace periods / blocks past-due & canceled |
| 5. Plan Capability Matrix: Evaluates row capabilities from PlanCapabilityEntity   |
| 6. Snapshot Limits: Evaluates JSON limits from feature_limits_json               |
| 7. Quota Counter: Atomic evaluation of numeric limit vs current authoritative use |
+-----------------------------------------------------------------------------------+
```

---

## 3. High-Priority Quotas & Enforced Modules

### 3.1. Candidate Application Quotas
Module 58 separates candidate job application quotas into two distinct metrics:
1. **Cumulative Submissions Quota** (`candidate.applications.submission` / `candidate.applications.total_submitted`):
   - Measures total lifetime or billing-cycle applications submitted by candidate.
   - Enforced in `JobApplicationServiceImpl.applyForJob` and `createApplication`.
   - Default Free Tier limit: 1 application.
2. **Concurrently Active Applications Quota** (`candidate.applications.active_concurrency` / `candidate.applications.active_concurrent`):
   - Measures non-terminal applications (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`).
   - Terminal states (`HIRED`, `REJECTED`, `WITHDRAWN`) release active concurrency capacity immediately.
   - Enforced in `JobApplicationServiceImpl.applyForJob` and `createApplication`.
   - Default Free Tier limit: 1 concurrent active application.

### 3.2. Concurrency Safety & Anti-Race-Condition Locking
To prevent race conditions where rapid simultaneous application submissions across different job postings sneak past quota boundaries:
- A per-candidate lock (`candidateApplicationLocks.computeIfAbsent(user.getId(), k -> new Object())`) synchronizes the critical section:
  ```java
  Object candidateLock = candidateApplicationLocks.computeIfAbsent(user.getId(), k -> new Object());
  synchronized (candidateLock) {
      // 1. Evaluate quota against DB counts
      // 2. Validate form and resume
      // 3. Save entity and flush to PostgreSQL
  }
  ```
- Because the row is flushed inside the synchronized block before the lock releases, concurrent threads immediately observe the updated persistent count. If quota is exceeded, an authoritative `UsageLimitExceededException` (HTTP 402 Payment Required) is thrown.

### 3.3. Company Job Postings Quotas
In `JobEntitlementServiceImpl`:
- **Active Job Concurrency Limit** (`recruiter.jobs.active_concurrency`): Evaluated dynamically from `PlanCapabilityEntity` or `feature_limits_json["recruiter.jobs.active_concurrency"]`.
- **Total Cumulative Posting Allowance** (`recruiter.jobs.posting_total`): Evaluated dynamically from `PlanCapabilityEntity` or `feature_limits_json["recruiter.jobs.posting_total"]`.
- Supports explicit numeric thresholds and unlimited quotas (`-1L` or `"unlimited"`).

### 3.4. Recruiter Seats Inventory
In `CompanySeatServiceImpl`:
- Resolves seat capacity via `recruiter.seats.team_capacity` in `PlanCapabilityEntity` or `feature_limits_json`.
- Accurately computes allocated seats (`SeatAllocationStatus.ALLOCATED`), reserved invitation seats (`InvitationStatus.PENDING`), and available remaining capacity.

### 3.5. Recruiter Talent Pools & Hiring Consensus
- `recruiter.talent_pools.basic`: Limits the number of talent pools created per organization in `RecruiterTalentPoolServiceImpl`.
- `recruiter.talent_pools.custom_tags`: Controls tag taxonomy creation.
- `recruiter.calibration.consensus`: Controls collaborative calibration consensus scoring in `HiringCalibrationServiceImpl`.

---

## 4. Mandatory Controls Protection Invariant

A strict security invariant is enforced across `EntitlementEvaluationServiceImpl`, `FeatureEntitlementMatrixServiceImpl`, and `EntitlementSecurityEvaluator`:
- Mandatory platform and security features (specifically `platform.auth.basic`, `platform.auth.mfa`, and any catalog entry with `classification = MANDATORY_PLATFORM` or `is_mandatory = true`) **can NEVER be restricted, gated, or disabled by subscription states**.
- Even when an account's subscription is in `EXPIRED`, `CANCELED`, `SUSPENDED`, or `PAST_DUE` state, identity authentication and multi-factor authentication are unconditionally granted.

---

## 5. Dynamic Runtime Endpoint & Frontend Integration

### 5.1. Runtime Summary Endpoint
`GET /api/v1/features/runtime/summary`:
- **Parameters**: `companyId` (optional), `audience` (`INDIVIDUAL_USER` | `COMPANY`, optional).
- **Authentication**: JWT Bearer token.
- **Response**: `ApiResponse<EntitlementResolutionSummaryDto>` containing:
  - `featuresIncluded`: Map of feature codes to boolean enablement flags.
  - `numericLimits`: Map of feature codes to configured numerical limits (-1 for unlimited).
  - `currentUsage`: Map of feature codes to authoritative persistent usage.
  - `remainingUsage`: Map of feature codes to remaining capacity (`limit - currentUsage`, or -1).
  - `unavailableReasons`: Human/machine diagnostic codes (`NOT_INCLUDED_IN_PLAN`, `SUBSCRIPTION_INACTIVE_OR_EXPIRED`, etc.).

### 5.2. Frontend Gating Utility (`entitlement-gate.js`)
Located at `src/main/resources/static/app/common/entitlement-gate.js`:
- Provides `window.EntitlementGate`:
  - `loadEntitlements(companyId, audience, forceRefresh)`: Client-side TTL caching (60s).
  - `isFeatureEnabled(featureKey)`: Instant boolean check.
  - `getRemainingCapacity(featureKey)`: Quota headroom check.
  - `applyGatingToDom(root)`: Declarative HTML attribute scanner:
    - `data-feature-gate="<featureKey>"`: Hides or disables DOM nodes if feature is locked.
    - `data-quota-gate="<featureKey>"`: Disables buttons if quota is exhausted.
    - `data-quota-display="<featureKey>"`: Dynamically injects formatted remaining/total counters.

---

## 6. Verification & Test Suite Execution

### 6.1. Module 58 Automated Test Suite (`EntitlementEnforcementIntegrationTest`)
Executed: `.\mvnw.cmd test -Dtest=EntitlementEnforcementIntegrationTest`

| Test Category | Test Name | Result |
| :--- | :--- | :---: |
| **1. Boolean Entitlement** | `testBooleanEntitlementAllowed` | **PASS** |
| | `testBooleanEntitlementDenied` | **PASS** |
| **2. Numeric Quotas** | `testWithinQuotaAllowed` | **PASS** |
| | `testQuotaExceededDenied` | **PASS** |
| | `testUnlimitedQuotaAllowsAnyUsage` | **PASS** |
| **3. Mandatory Invariant** | `testMandatoryFeaturesNeverRestricted` | **PASS** |
| | `testCatalogMandatoryEntryAlwaysAllowed` | **PASS** |
| **4. Dependencies & Status** | `testDependencyNotSatisfied` | **PASS** |
| | `testInactiveSubscriptionDenial` | **PASS** |
| **5. Quota Separation** | `testQuotaSeparation` | **PASS** |
| **6. Concurrency Safety** | `testSimultaneousSubmissionsSerializeSafely` (10 racing threads) | **PASS** |
| **7. Tenant Isolation** | `testTenantIsolationDenied` | **PASS** |
| | `testActiveMemberAuthorized` | **PASS** |
| **8. Runtime Summary** | `testRuntimeSummaryCalculations` | **PASS** |
| **Total** | **14 Tests Run, 0 Failures, 0 Errors, 0 Skipped** | **PASS** |

### 6.2. Cross-Module Regression Verification
Executed: `.\mvnw.cmd test '-Dtest=SubscriptionFeatureCatalogTest,DynamicPlanBuilderTest,ApplicationSubmissionAndDuplicatePolicyTest,HiringCalibrationTest,RecruiterTalentPoolsTest'`

| Test Suite | Module Area | Tests Run | Result |
| :--- | :--- | :---: | :---: |
| `SubscriptionFeatureCatalogTest` | Module 56 Feature Catalog | 11 | **PASS** |
| `DynamicPlanBuilderTest` | Module 57 Dynamic Plan Builder | 8 | **PASS** |
| `ApplicationSubmissionAndDuplicatePolicyTest` | Module 18 Application Submission & REC-001 Policy | 14 | **PASS** |
| `HiringCalibrationTest` | Module 55 Collaborative Hiring Consensus | 10 | **PASS** |
| `RecruiterTalentPoolsTest` | Module 54 Recruiter Talent Pools | 11 | **PASS** |
| **Total Regression Suite** | **54 Tests Run, 0 Failures, 0 Errors, 0 Skipped** | **54 / 54** | **PASS** |

---

## 7. Modified & Created Artifacts

1. `src/main/java/com/hyrrapp/modules/billing/dto/EntitlementResolutionSummaryDto.java` — Added `remainingUsage` and `unavailableReasons`.
2. `src/main/java/com/hyrrapp/modules/billing/entitlement/EntitlementEvaluationServiceImpl.java` — Dynamic `PlanCapabilityRepository` evaluation, `feature_limits_json` evaluation, mandatory feature protection, and status gating.
3. `src/main/java/com/hyrrapp/modules/billing/matrix/FeatureEntitlementMatrixServiceImpl.java` — Dynamic catalog lookup, mandatory platform invariants, authoritative tenant checks, and standardized denial error codes.
4. `src/main/java/com/hyrrapp/modules/billing/security/EntitlementSecurityEvaluator.java` — Dynamic catalog loading, authoritative usage and remaining quota calculations, candidate prefix routing.
5. `src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java` — Cumulative vs. concurrent application quota enforcement with thread-safe candidate synchronization.
6. `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobEntitlementServiceImpl.java` — Dynamic plan capability integration for `recruiter.jobs.active_concurrency` and `recruiter.jobs.posting_total`.
7. `src/main/java/com/hyrrapp/modules/billing/seat/CompanySeatServiceImpl.java` — Dynamic seat capacity evaluation for `recruiter.seats.team_capacity`.
8. `src/main/java/com/hyrrapp/modules/billing/controller/FeatureRuntimeCustomerController.java` — Added `GET /api/v1/features/runtime/summary`.
9. `src/main/resources/static/app/common/entitlement-gate.js` — Client-side feature gating, quota inspection, and DOM attribute binder.
10. `src/test/java/com/hyrrapp/modules/billing/entitlement/EntitlementEnforcementIntegrationTest.java` — 14 comprehensive integration tests.
11. `docs/subscription/MODULE_58_APPLICATION_WIDE_ENTITLEMENT_ENFORCEMENT_IMPLEMENTATION_REPORT.md` — Authoritative verification report.

---

## 8. Conclusion

Module 58 is fully implemented, verified, and certified with status **PASS**. HirrApp now possesses an enterprise-grade, concurrency-safe, multi-tenant entitlement enforcement engine that authoritatively links the centralized subscription catalog and plan configurations to every active feature across candidate, recruiter, company, and administrative workflows. Ready for Module 59 (Plan Propagation & Audit Logging).

