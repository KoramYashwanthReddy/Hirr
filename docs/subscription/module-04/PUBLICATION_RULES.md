# HirrApp Subscription Platform — Module 04: Publication Rules & Effective Version Resolution

## 1. Publication Invariants & Validation

Before any plan version is published through [`PlanCatalogService.publishVersion`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/PlanCatalogService.java), the following domain invariants must be satisfied:

1. **State Guard:** The version must currently be in `DRAFT` status. Publishing a version that is already `PUBLISHED` is an idempotent no-op. Transitioning from `RETIRED` or `ARCHIVED` throws [`InvalidPlanVersionTransitionException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/InvalidPlanVersionTransitionException.java).
2. **Pricing Non-Negativity:** `price >= 0` with a valid ISO-4217 currency code (e.g., `INR`, `USD`).
3. **Billing Interval Validity:** Must be a valid `BillingInterval` (`MONTHLY`, `ANNUAL`).
4. **Trial Period Safety:** `trialPeriodDays >= 0`.
5. **Audience Alignment:** The audience must match the parent plan definition (`COMPANY` vs `INDIVIDUAL_USER`).

---

## 2. Automatic Retirement of Previous Published Versions

To prevent multiple conflicting published versions for a single plan offering:
* When a version is published, [`PlanCatalogServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/impl/PlanCatalogServiceImpl.java) automatically finds any previously `PUBLISHED` version for that `planId`.
* The previous version is transitioned to `RETIRED` with `effectiveEndDate = now()`.
* An audit event `RETIRE_PLAN_VERSION` is recorded.
* The newly published version becomes the active commercial offering:
  * `parentPlan.activeVersionId = newVersion.id`
  * `parentPlan.currentVersionNumber = newVersion.versionNumber`
  * The parent plan's denormalized pricing mirror is synchronized.

---

## 3. Effective Version Resolution for Subscriptions

When a customer initiates checkout or a subscription renewal is evaluated:
1. The lifecycle engine calls `resolveEffectiveVersionForSubscription(planId)`.
2. The service looks up `plan.activeVersionId` (or latest `PUBLISHED` version).
3. If the plan was created prior to Module 04 and has no versions in `billing_plan_versions`, `ensurePlanHasVersions(plan)` automatically synthesizes a baseline Version 1 in `PUBLISHED` status mirroring the plan's existing configuration.
4. The resulting `planVersionId` is saved to `SubscriptionEntity.planVersionId`.
