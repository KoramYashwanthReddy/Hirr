# HirrApp Module 27 — Plan Versioning & Controlled Publication

## 1. Plan Version Lifecycle & State Machine

Plans in HirrApp undergo controlled version governance to ensure enterprise reproducibility and zero downtime for active company subscribers.

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Create New Plan or Branch Version
    DRAFT --> SUBMITTED: Submit for Governance Review
    SUBMITTED --> DRAFT: Return for Revision / Rejection
    SUBMITTED --> APPROVED: Reviewer Approval
    APPROVED --> PUBLISHED: Controlled Activation
    PUBLISHED --> RETIRED: Superseded by Newer Published Version
    PUBLISHED --> ARCHIVED: Decommissioned
    RETIRED --> [*]
    ARCHIVED --> [*]
```

### Version State Definitions:
* `DRAFT`: Mutable working copy where super administrators configure checkboxes, numeric limits, and structured configurations. Multiple draft revisions can be saved before review.
* `SUBMITTED`: Configuration frozen for compliance and managerial sign-off.
* `APPROVED`: Verified against business rules and ready for deployment.
* `PUBLISHED`: **Strictly Immutable**. Currently active for new subscription purchases and plan upgrades. Existing subscribers bound to this version continue on this version until explicit migration.
* `RETIRED`: Historical version preserved for tenant contract grandfathering and financial audit.

---

## 2. Immutability Enforcement & Historical Grandfathering

To prevent unexpected mid-billing-cycle capability revoking:
1. **Direct Mutations Blocked on Published Versions:** Attempting to update a plan capability row whose associated `plan_version_id` points to a `PUBLISHED` or `RETIRED` version throws `400 Bad Request: "Published plan versions are immutable; create a draft version to propose modifications."`
2. **Versioned Capabilities Architecture:**
   * Table `billing_plan_versions` stores the immutable metadata snapshot (`version_number`, `effective_from`, `published_by`, `change_notes`).
   * Table `billing_plan_capabilities` links every entitlement row to `plan_id` and `plan_version_id`.
   * When publishing, capabilities from the draft version are sealed and flagged with the new version ID.
3. **Grandfathered Tenant Retention:** Table `billing_subscriptions` stores `plan_id` and `plan_version_id`. Entitlement evaluations for established subscribers look up their assigned `plan_version_id`, ensuring legacy companies keep their contracted capabilities even when a newer public plan version lowers limits or replaces features.

---

## 3. Publication Verification Checklist

Before `ControlledPlanPublishingService` permits version transition from `APPROVED` to `PUBLISHED`:
1. **Dependency Engine Zero-Error Pass:** Full DAG evaluation verifying no missing prerequisites or mutual incompatibilities.
2. **Mandatory Platform Feature Presence:** Ensures `APPLICATION_PIPELINE` is enabled.
3. **Price & Currency Integrity:** Validates positive pricing, currency code ISO-4217 compliance, and billing interval validity.
4. **Audit Trail Generation:** Emits a `PLAN_VERSION_PUBLISHED` audit log capturing administrator ID, timestamp, prior active version ID, and complete diff JSON.
5. **Cache Invalidation:** Broadcasts cache clearance to Redis cluster so all connected instances immediately evaluate against the newly published plan definitions.

