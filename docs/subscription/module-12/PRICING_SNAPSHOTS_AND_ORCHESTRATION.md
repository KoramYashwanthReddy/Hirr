# Module 12 — Pricing Snapshots, Discounts & Proration Orchestration

## 1. Authoritative Pricing Snapshots

A critical security and financial invariant in HirrApp is that **clients never dictate prices, discounts, or financial adjustments**.

When a customer initiates checkout:
1. The backend resolves the published plan and effective plan version via `PricingEngineService` and `PlanCatalogService`.
2. Base price is determined from the published catalog for the selected billing interval (`MONTHLY` or `ANNUAL` with standard 20% discount).
3. If the operation is a `PLAN_CHANGE`:
   - `SubscriptionPlanChangeService.previewPlanChange` is invoked to calculate exact proration:
     - `proratedUnusedAmount` (credit for remaining unused days on current plan)
     - `proratedChargeAmount` (gross charge for new plan for remaining period)
     - `netAmountDue` (`max(0, proratedChargeAmount - proratedUnusedAmount)`)
4. If a `couponCode` is provided:
   - Validated server-side via `CouponService.validateCoupon` against plan, interval, audience, and temporal restrictions.
   - If valid, reserved via `CouponService.reserveCoupon`.
   - `discountAmount` and `finalAmount` calculated authoritatively.
5. `CheckoutPricingSnapshot` value object is created and serialized to JSON in `billing_checkout_sessions.pricing_snapshot_json`.

---

## 2. Immutable Snapshot Schema

```json
{
  "planId": 2,
  "planVersionId": 1,
  "planCode": "PRO_TIER",
  "planName": "Professional Plan",
  "billingInterval": "MONTHLY",
  "currency": "INR",
  "basePrice": 2999.00,
  "baseAmount": 2999.00,
  "couponCode": "SAVE30",
  "discountAmount": 899.70,
  "prorationCredit": 0.00,
  "prorationDebit": 0.00,
  "prorationNetAdjustment": 0.00,
  "taxRate": 0.00,
  "taxAmount": 0.00,
  "payableAmount": 2099.30,
  "effectiveAt": "2026-10-18T00:20:00Z",
  "termsHash": "e1f3a2b4"
}
```

### Snapshot Immutability Guarantee
Once saved in the checkout session, this snapshot cannot be altered by administrative plan updates or coupon deactivations. It represents the binding contract for this purchase session.

---

## 3. Zero-Cost Checkout Handling
If a coupon (e.g., 100% discount) or proration credit results in `payableAmount == 0.00`:
- External gateway calls are bypassed.
- An internal transaction `TXN-ZERO-...` is recorded as `SUCCEEDED` with `provider = MANUAL`.
- The subscription is fulfilled and activated immediately.
- The coupon redemption is finalized.
- An official invoice with total 0.00 is generated and sent to the customer.
