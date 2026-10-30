# Module 59: Subscription Configuration Audit, Versioning, Approval & Safe Propagation — Implementation Report

**Status:** `PASS`  
**Application:** HirrApp Enterprise Recruitment Platform  
**Architecture Domain:** Centralized Subscription Platform & Entitlement Governance  
**Implemented Date:** 2026-10-30  
**Java Version:** 21 LTS  
**Spring Boot:** 3.5.x  
**Database:** PostgreSQL 16  
**Cache Engine:** Redis & Local Generation Invalidation  

---

## 1. Executive Summary

Module 59 implements a production-grade, enterprise-scale subscription configuration governance system for HirrApp. Building upon the canonical foundations established in Module 56 (Feature Catalog & Entitlement Registry), Module 57 (Dynamic Plan Builder), and Module 58 (Application-Wide Entitlement Enforcement), Module 59 guarantees that all subscription plans, feature entitlements, numeric quotas, structured configurations, and pricing revisions are:

1. **Strictly Versioned:** Every plan change exists as an immutable historical or forward version entity (`billing_plan_versions`) moving through deterministic lifecycle states (`DRAFT` &rarr; `VALIDATED` &rarr; `PENDING_APPROVAL` &rarr; `APPROVED` &rarr; `PUBLISHED` &rarr; `SUPERSEDED` / `RETIRED` / `ARCHIVED`).
2. **Auditable & Tamper-Evident:** All modifications, validations, submissions, approvals, rejections, activations, and restorations are timestamped and signed through `BillingAuditTrailService` with SHA-256 tamper-evident hash chaining.
3. **Protected by Multi-Person Separation of Duties:** An author/editor cannot self-approve their own proposed plan draft when approval is required or when sensitive downgrades exist (e.g., quota cuts, feature revocations, price hikes).
4. **Impact-Aware Previews:** Pre-publication diffing identifies all added, removed, and modified limits while calculating the exact count of active and trialing subscriptions impacted across the tenant ecosystem (`SubscriptionRepository.countActiveOrTrialingSubscriptionsByPlanId`).
5. **Optimistically Concurrency-Safe:** Protected by JPA `@Version` concurrency tokens preventing race conditions and silent overwrites.
6. **Atomically Propagated:** Activating an approved version atomically updates parent plan terms, updates active version pointers, supersedes prior published versions, synchronizes version capabilities into live baseline capabilities (`PlanCapabilityEntity`), invalidates Redis catalog and tenant entitlement caches via `SubscriptionCacheService`, and emits transactional outbox domain events (`subscription_plan.version_activated`).
7. **Safe Rollback Protocol:** Rolling back to a historical version **never** deletes or mutates immutable historical records; instead, it synthesizes a new forward `DRAFT` version replicating the historical snapshot, preserving complete audit lineage.

---

## 2. Architecture & Lifecycle State Machine

```
   [DRAFT]  <-------------------------------------------------+
      |                                                       |
  (Validate)                                                  |
      v                                                       |
 [VALIDATED]                                                  |
      |                                                       |
  (Submit)                                                (Reject)
      v                                                       |
[PENDING_APPROVAL] -------------------------------------------+
      |
  (Approve by distinct reviewer)
      v
 [APPROVED / VALIDATED]
      |
  (Activate / Publish)
      v
 [PUBLISHED (Active)] ----(New version activated)----> [SUPERSEDED]
      |                                                     |
  (Sunset)                                                  |
      v                                                     v
 [DEPRECATED] -----------> [RETIRED] -------------> [ARCHIVED]
```

### Lifecycle State Invariants
- `DRAFT`: Newly created or cloned version. Commercial terms and capability quotas are fully editable. Not purchasable or visible to end users.
- `VALIDATED`: Syntactically and semantically validated against catalog rules (e.g., mandatory capabilities like identity/auth cannot be disabled; numeric limits conform to catalog constraints).
- `PENDING_APPROVAL`: Awaiting formal 4-eyes review. Separation of duties strictly enforced: `version.createdBy` and `version.updatedBy` cannot match `actorEmail`.
- `PUBLISHED`: Authoritative, immutable active version. Terms are live across the application.
- `SUPERSEDED`: Replaced by a newer published version. Existing subscribers retain grandfathered contract limits unless migrated.
- `DEPRECATED`: Soft-deprecated. Hidden from checkout, but existing subscribers continue without interruption.
- `RETIRED`: Hard-retired. Terminal state for legacy plans.

---

## 3. Core Component Implementation Details

### 3.1. Plan Version Governance Service
- **Interface:** [`PlanVersionGovernanceService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/PlanVersionGovernanceService.java)
- **Implementation:** [`PlanVersionGovernanceServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/impl/PlanVersionGovernanceServiceImpl.java)

Key operations implemented:
- `createOrUpdateDraftVersion(planId, request, changeNotes, actorEmail)`: Creates or updates an editable draft version, saves version-scoped capabilities (`PlanCapabilityEntity.planVersionId = draft.getId()`), validates against mandatory feature invariants, serializes `featureLimitsJson`, and stamps an audit event.
- `previewVersionDiffAndImpact(planId, draftVersionId)`: Calculates added features, revoked features, modified quota deltas, assesses sensitive downgrades, queries `affectedSubscribersCount`, and flags whether multi-person approval is mandatory.
- `submitForApproval(planId, versionId, changeNotes, actorEmail)`: Transitions a validated draft to `PENDING_APPROVAL`.
- `approveVersion(planId, versionId, request, actorEmail)`: Verifies that the approver is not the creator/updater when `allowSelfApproval == false`. Stamps approval timestamp, approver email, and approval notes.
- `rejectVersion(planId, versionId, reason, actorEmail)`: Reverts pending version to `DRAFT` with recorded feedback.
- `activateApprovedVersion(planId, versionId, expectedPlanVersion, actorEmail)`:
  - Enforces optimistic lock token (`expectedPlanVersion == plan.getVersion()`).
  - Sets previous published versions to `SUPERSEDED`.
  - Sets target version to `PUBLISHED` with effective dates.
  - Updates `SubscriptionPlanEntity` active pointers and serialized limits.
  - Synchronizes version capabilities into unversioned baseline capabilities (`planVersionId is null`) for immediate runtime reflection in Module 58.
  - Invalidates distributed Redis catalog cache and tenant entitlement generation tokens.
  - Publishes outbox domain event `EventType.SUBSCRIPTION_PLAN_CHANGED` (`action: VERSION_ACTIVATED`).
  - Records tamper-evident cryptographic audit entry.
- `restoreHistoricalVersion(planId, historicalVersionId, reason, actorEmail)`: Creates a new forward draft version (e.g. Version 4 when restoring Version 1), copies historical limits and capabilities, and preserves past history intact.

### 3.2. Super Admin Plan Builder Controller Extensions
- **Controller:** [`SuperAdminPlanBuilderController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/planbuilder/SuperAdminPlanBuilderController.java)
- Secured with `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")`.

Endpoints exposed:
- `GET    /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions`
- `GET    /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/draft`
- `GET    /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/preview`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/validate`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/submit`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/approve`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/reject`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/activate`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/restore`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/schedule`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/deprecate`
- `POST   /api/v1/superadmin/subscription/plan-builder/plans/{planId}/versions/{versionId}/retire`

### 3.3. Frontend Governance UI Integration
- **HTML:** [`src/main/resources/static/app/superadmin/plan-builder/index.html`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/plan-builder/index.html)
- **API Client:** [`src/main/resources/static/app/superadmin/plan-builder/plan-builder.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/plan-builder/plan-builder.api.js)
- **Controller:** [`src/main/resources/static/app/superadmin/plan-builder/plan-builder.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/plan-builder/plan-builder.js)
- **Styles:** [`src/main/resources/static/app/superadmin/plan-builder/plan-builder.css`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/plan-builder/plan-builder.css)

UI Enhancements:
- **Version Banner & Action Controls:** Displays active version badge, last updated timestamp, "Version History & Governance", and "Save as Draft Version" buttons.
- **Version History & Governance Modal:** Chronological table displaying all revisions with status badges (`PUBLISHED`, `VALIDATED`, `PENDING_APPROVAL`, `DRAFT`, `SUPERSEDED`, `RETIRED`), author/updater details, change summaries, approval timestamps, and contextual actions ("Preview Diff", "Submit for Approval", "Approve", "Reject", "Activate", "Restore This Version").
- **Version Diff & Impact Modal:** Displays affected subscriber count, governance notices, sensitive downgrade alerts, and clear diffs of modified limits and added/revoked features.

---

## 4. Verification & Testing

### 4.1. Unit & Integration Test Suite
Test file: [`PlanConfigurationGovernanceTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/billing/governance/PlanConfigurationGovernanceTest.java)

| Test Suite / Case | Assertion Target | Result |
| :--- | :--- | :--- |
| `testCreateDraftVersionSuccess` | Creates draft with version-scoped capabilities & schema validation | `PASS` |
| `testCannotDisableMandatoryFeatureInDraft` | Enforces catalog constraint preventing disabling mandatory features (`core.auth`) | `PASS` |
| `testDiffIdentifiesSensitiveDowngradeAndImpact` | Identifies quota cuts as sensitive downgrades and computes affected subscribers | `PASS` |
| `testSeparationOfDutiesSelfApprovalForbidden` | Prevents authors from approving their own drafts (`AccessDeniedException`) | `PASS` |
| `testApprovalByDistinctReviewerSucceeds` | Permits distinct supervisor/reviewer to approve version | `PASS` |
| `testRejectionRevertsToDraft` | Rejection sets status back to `DRAFT` with recorded rationale | `PASS` |
| `testAtomicActivationWorkflow` | Supersedes past version, publishes new version, updates plan, syncs baseline capabilities, invalidates cache, publishes outbox event | `PASS` |
| `testOptimisticLockingConflict` | Rejects activation when plan version token mismatches | `PASS` |
| `testSafeRollbackCreatesForwardDraft` | Generates forward draft Version 3 from historical Version 1 without mutating history | `PASS` |

### 4.2. JavaScript Domain Logic Unit Tests
Test file: [`src/test/javascript/module59-version-governance.test.mjs`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/javascript/module59-version-governance.test.mjs)
- Quota reduction & feature revocation sensitive downgrade evaluation: `PASS`
- Separation of duties author approval gating: `PASS`
- Safe rollback forward version calculation: `PASS`

### 4.3. Full Multi-Module Regression Results
Executed via `.\mvnw.cmd test '-Dtest=SubscriptionFeatureCatalogTest,DynamicPlanBuilderTest,EntitlementEnforcementIntegrationTest,ApplicationSubmissionAndDuplicatePolicyTest,PlanConfigurationGovernanceTest'`:

```
[INFO] Results:
[INFO] 
[INFO] Tests run: 56, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] Total time:  42.449 s
[INFO] Finished at: 2026-10-30T03:40:23+05:30
[INFO] ------------------------------------------------------------------------
```

---

## 5. Summary of Deliverables

1. `PlanVersionGovernanceService.java` & `PlanVersionGovernanceServiceImpl.java`: Comprehensive plan version governance, 4-eyes separation of duties, atomic activation, and safe restoration.
2. `ControlledPlanPublishingServiceImpl.java` & `PlanVersionDiffDto.java`: Enriched with subscriber impact analysis, sensitive downgrade detection, and approval gating flags.
3. `SuperAdminPlanBuilderController.java`: Fully exposed versioning endpoints with role-based security.
4. `index.html`, `plan-builder.api.js`, `plan-builder.js`, `plan-builder.css`: Interactive Super Admin Version History, Impact Diffing, and Restoration UI.
5. `PlanConfigurationGovernanceTest.java`: 9 targeted governance tests (`BUILD SUCCESS`).
6. `module59-version-governance.test.mjs`: Node.js unit tests (`3 pass, 0 fail`).
7. Full 56-test regression suite across Modules 56, 57, 58, and 59: **All passing without regressions**.

