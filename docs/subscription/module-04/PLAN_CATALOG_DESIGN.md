# HirrApp Subscription Platform — Module 04: Plan Catalog Design

## 1. Executive Summary

Module 04 establishes a production-grade, centralized **Subscription Plan Catalog & Versioning Engine** for the HirrApp platform. The catalog models three distinct domain concepts:

1. **Plan Definition (`SubscriptionPlanEntity`):** Represents the stable, perpetual identity of a commercial offering (e.g., `PRO_MONTHLY`, `ENTERPRISE_ANNUAL`), its target audience, and active version pointers.
2. **Plan Version (`PlanVersionEntity` & `PlanVersionAggregate`):** Represents an immutable revision of commercial terms, pricing, limits, and feature entitlements.
3. **Customer Subscription (`SubscriptionEntity`):** Represents an active customer agreement referencing both the stable plan definition and the exact immutable plan version purchased.

---

## 2. Core Entities and Domain Fields

### A. Plan Definition (`SubscriptionPlanEntity`)
* **`id`:** Long (Primary Key)
* **`code`:** Stable, unique plan identifier (e.g. `STARTER_MONTHLY`, `PRO_ANNUAL`).
* **`name`:** Commercial offering name.
* **`description`:** High-level description of offering.
* **`audience`:** `PlanAudience` (`COMPANY`, `INDIVIDUAL_USER`).
* **`status`:** `PlanStatus` (`DRAFT`, `ACTIVE`, `INACTIVE`, `ARCHIVED`).
* **`currentVersionNumber`:** Integer (active version number, defaults to 1).
* **`activeVersionId`:** Long (foreign reference pointing to active `PlanVersionEntity`).
* **Commercial Term Mirrors (Denormalized for backward compatibility):**
  * `price`: `BigDecimal` (current active price)
  * `currency`: `String` (e.g. `INR`)
  * `billingInterval`: `BillingInterval` (`MONTHLY`, `ANNUAL`)
  * `trialPeriodDays`: `Integer`
  * `featuresJson`: `String` (TEXT)
  * `featureLimitsJson`: `String` (TEXT)

### B. Plan Version (`PlanVersionEntity` / `PlanVersionAggregate`)
* **`id`:** Long (Primary Key)
* **`planId`:** Long (FK to `billing_subscription_plans.id`)
* **`planCode`:** Stable plan code for fast lookup
* **`versionNumber`:** Integer (Unique per plan: `uq_plan_version_number(plan_id, version_number)`)
* **`name`:** Display name for this specific version revision
* **`description`:** Detailed version description
* **`audience`:** `PlanAudience`
* **`billingInterval`:** `BillingInterval`
* **`price`:** `BigDecimal(12, 2)` (Commercial term - immutable once published)
* **`currency`:** `String(10)` (Commercial term - immutable once published)
* **`trialPeriodDays`:** `Integer` (Commercial term - immutable once published)
* **`featuresJson`:** `TEXT` (Commercial term - immutable once published)
* **`featureLimitsJson`:** `TEXT` (Commercial term - immutable once published)
* **`status`:** `PlanVersionStatus` (`DRAFT`, `PUBLISHED`, `RETIRED`, `ARCHIVED`)
* **`effectiveStartDate`:** `LocalDateTime`
* **`effectiveEndDate`:** `LocalDateTime` (set upon retirement)
* **`changeSummary`:** `String(500)` (business justification for revision)
* **`publishedAt`:** `LocalDateTime`
* **`publishedBy`:** `String` (authenticated admin email)
* **`version`:** `Long` (JPA `@Version` for optimistic locking)
