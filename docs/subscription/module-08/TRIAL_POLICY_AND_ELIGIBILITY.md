# Module 08 — Trial Policy, Domain Design & Eligibility Engine

## 1. Executive Summary

Module 08 implements the centralized, authoritative **Subscription Trials, Eligibility & Conversion Engine** for HirrApp. Free trials represent a critical commercial acquisition channel for both individual job seekers (`INDIVIDUAL_USER`) and corporate employers (`COMPANY`). However, unconstrained trials create severe risks of financial leakage, quota abuse, duplicate consumption, and accidental surprise billing.

This module guarantees:
1. **Server-Side Authoritative Eligibility:** Eligibility is never evaluated on or trusted from the client. Every evaluation re-checks plan configurations, account history, active subscriptions, and company membership.
2. **Separation of Ownership Scopes:** Individual trials are bound to user IDs, while Company trials are bound to the corporate organization (`company_id`). Joining a company that already consumed a trial does not allow an individual to re-trigger a company trial, and company recruiters cannot initiate trials without `COMPANY_OWNER` or `COMPANY_ADMIN` authority.
3. **Deterministic Boundary Arithmetic:** All trial boundaries adhere to Module 07 calendar arithmetic, calculating exact timestamps down to the second.
4. **Zero Early Charges & Zero Fake Payments:** No charges are initiated during a trial, and trials cannot convert to active paid subscriptions without verified third-party payment confirmation.

---

## 2. Policy Configuration Model

Trial policies are configured directly on the authoritative plan entities:
* `SubscriptionPlanEntity`: Catalog plan definition (`trialPeriodDays`).
* `PlanVersionEntity`: Immutable plan version snapshot (`trialPeriodDays`).

### Policy Attributes & Validation Rules

| Attribute | Type | Default | Validation Constraint | Description |
| :--- | :--- | :--- | :--- | :--- |
| `trialPeriodDays` | `Integer` | `0` | `>= 0` (Reject negative) | Number of calendar days granted for free trial access. If `0`, trials are disabled for this plan. |
| `audience` | `PlanAudience` | Required | `INDIVIDUAL_USER` or `COMPANY` | Determines ownership scope for eligibility evaluation. |
| `status` | `PlanStatus` | `ACTIVE` | Must be `ACTIVE` | Trials cannot be started on `DRAFT`, `INACTIVE`, or `ARCHIVED` plans. |
| `price` | `BigDecimal` | Required | `>= 0.00` | Regular post-trial price snapshot for conversion estimation. |

---

## 3. Eligibility Decision Matrix

Authoritative eligibility is evaluated by `SubscriptionTrialService.evaluateEligibility()` returning a typed `TrialEligibilityDto`:

```mermaid
graph TD
    A[Trial Request] --> B{Plan Has Trials? trialPeriodDays > 0}
    B -- No --> C[PLAN_DOES_NOT_SUPPORT_TRIAL]
    B -- Yes --> D{Audience Scope}
    D -- COMPANY --> E{Actor is OWNER/ADMIN?}
    E -- No --> F[UNAUTHORIZED]
    E -- Yes --> G{Company Consumed Trial?}
    G -- Yes --> H[TRIAL_ALREADY_CONSUMED]
    G -- No --> I{Active Paid Sub Exists?}
    I -- Yes --> J[ACTIVE_SUBSCRIPTION_EXISTS]
    I -- No --> K[ELIGIBLE]
    D -- INDIVIDUAL_USER --> L{User Consumed Trial?}
    L -- Yes --> H
    L -- No --> M{Active Paid Sub Exists?}
    M -- Yes --> J
    M -- No --> K
```

### Eligibility Reasons (`TrialEligibilityReason`)

* `ELIGIBLE`: Account is fully permitted to initiate a trial period.
* `PLAN_DOES_NOT_SUPPORT_TRIAL`: Selected plan has `trialPeriodDays <= 0` or null.
* `TRIAL_ALREADY_CONSUMED`: The user or company billing account has already utilized their lifetime trial allowance.
* `ACTIVE_SUBSCRIPTION_EXISTS`: An active paid subscription is already in effect.
* `ACCOUNT_RESTRICTED`: The billing account is suspended, terminated, or delinquent.
* `INCOMPATIBLE_AUDIENCE`: An individual requested a company plan without active company membership.
* `UNAUTHORIZED`: A recruiter or non-admin member attempted to initiate a company trial without requisite organizational privileges.
