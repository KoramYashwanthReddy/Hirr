# BILLING PERIOD & PRICING

## Module 17 — HirrApp Subscription Platform

---

## 1. Calendar-Aware Billing Period Calculation

Module 17 integrates directly with Module 07's `BillingScheduleCalculator`.

### 1.1 Anchor Day Preservation & Month-End Snapping
To eliminate cumulative calendar drift:
- When calculating monthly periods for a subscription anchored on the 31st:
  - January 31 -> snaps to February 28 (or 29 in leap years).
  - Next interval advances to March 31 (anchor day 31 is restored).
- Prevents drift caused by simplistic `now.plusMonths(1)` arithmetic.

### 1.2 Interval Support
- `DAY`: daily renewals (`plusDays(count)`)
- `WEEK`: weekly renewals (`plusWeeks(count)`)
- `MONTH`: calendar-aware monthly renewals
- `YEAR`: annual renewals

---

## 2. Server-Authoritative Renewal Pricing

The renewal price is deterministically derived by `RenewalPricingServiceImpl`:

1. **Scheduled Plan Change**: If `sub.getPendingPlanId() != null`, the renewal amount is derived from the target plan / plan version.
2. **Published Plan Version**: If `sub.getPlanVersionId() != null`, resolves the price specified in `PlanVersionEntity`.
3. **Plan Baseline**: Falls back to `SubscriptionPlanEntity.price`.
4. **Grandfathered/Contract Price**: Respects `sub.currentPrice` if custom contract terms were established.
5. **Pricing Snapshot**: Generates an immutable JSON snapshot persisted in `billing_subscription_renewals.pricing_snapshot_json`:
   ```json
   {
     "planId": 1,
     "planVersionId": 10,
     "planCode": "pro",
     "billingInterval": "MONTHLY",
     "baseAmount": 4999.00,
     "discountAmount": 0.00,
     "finalAmount": 4999.00,
     "currency": "INR",
     "calculatedAt": "2026-10-18T02:30:00"
   }
   ```
