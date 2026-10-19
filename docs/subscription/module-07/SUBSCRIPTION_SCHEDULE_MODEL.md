# Module 07 — Subscription Schedule Model & Lifecycle Invariants

## 1. Domain Schedule Representation
Subscription schedules in HirrApp represent the exact timing and boundary rules governing recurring billing.

### Core Concepts:
- **Anchor Day (`billing_anchor_day`):** Integer (1-31) representing the baseline monthly renewal day.
- **Interval Unit & Count (`interval_unit`, `interval_count`):** Flexible cycle cadence.
- **Current Period Boundaries (`current_period_start`, `current_period_end`):** The exact active contractual service window.
- **Next Renewal Date (`next_billing_date` / `renewal_date`):** The scheduled moment when the upcoming billing transaction is triggered.
- **Trial Expiration (`trial_expiration_date`):** Boundary when trial mode ends and paid billing commences.
- **Last Successful Renewal (`last_successful_renewal_date`):** Timestamp of the most recent confirmed payment transaction.

---

## 2. Invariants & Security Rules

1. **Separation of Schedule from Payment Execution:**
   Computing or inspecting a schedule NEVER generates financial charges or records synthetic payments.
2. **Strict Advancement on Payment Success Only:**
   A billing period (`currentPeriodStart`, `currentPeriodEnd`, `nextBillingDate`) advances ONLY after a verified, successful payment transaction is confirmed (`TransactionStatus.SUCCEEDED`).
3. **Non-Advancement on Payment Failure:**
   When a payment fails or is declined, `currentPeriodEnd` and `nextBillingDate` remain stationary. The subscription transitions to `IN_GRACE_PERIOD`, retry counters increment, but billing dates are never skipped or pushed forward.
4. **Trial-to-Paid Boundary Protection:**
   Active trial subscriptions (`isTrialActive() == true`) cannot enter paid renewal cycles prior to `trialExpirationDate`. The first paid cycle start date is anchored strictly at the trial expiration timestamp.
5. **Terminal State Invariant:**
   Canceled (`CANCELED`) or Expired (`EXPIRED`) subscriptions are rejected from automatic renewal advancement (`InvalidScheduleTransitionException`).
