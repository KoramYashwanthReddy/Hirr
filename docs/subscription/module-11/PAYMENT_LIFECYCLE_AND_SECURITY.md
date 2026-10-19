# Module 11 — Payment Lifecycle, Security Boundaries & Entitlement Flow

## 1. Core Security Principles

### 1.1. SEC-01: Zero Untrusted Frontend Payment Assertions
Under no circumstances is a frontend callback, redirect parameter, or client-supplied status treated as proof of payment.
- Browser completion simply cues a backend cryptographic verification.
- Subscription activation occurs **only** when `PaymentOrchestrationService.verifyAndActivatePayment` confirms cryptographic validity or authoritative provider status.

### 1.2. SEC-02: Server-Authoritative Financial Integrity
- The client cannot dictate subscription prices, currency, or discounts.
- All amounts are computed server-side via `PricingEngineService` (Module 05/06) and discounted through `CouponService` (Module 10).
- If a client tampers with or passes an altered amount during verification, the verification fails.

### 1.3. SEC-03: Multi-Tenant Billing Account Ownership
- Every checkout operation resolves the authoritative `BillingAccountEntity` via `BillingOwnershipGuard`.
- Direct Object Reference (IDOR) attacks are intercepted: Users cannot create orders, inspect payments, or refresh transactions belonging to another individual or company billing account.

---

## 2. Payment State Machine (`PaymentNormalizedStatus`)

Internal statuses map canonically to `TransactionStatus`:

```
                       [ CREATED ]
                            │
               (Create Provider Order)
                            │
                            ▼
                    [ ORDER_PENDING ]
                     /             \
       (Crypto Verification)    (Timeout / Abandonment)
                   /                 \
                  ▼                   ▼
           [ SUCCEEDED ]          [ FAILED / CANCELLED ]
                  │
          (Refund Initiated)
                  │
                  ▼
            [ REFUNDED ]
```

### Invariant Rules:
1. `ORDER_PENDING` does **not** grant paid entitlements.
2. `FAILED`, `CANCELLED`, and `EXPIRED` are terminal states; no access is granted.
3. Once a transaction reaches `SUCCEEDED`, it cannot be downgraded to `PENDING` by a stale background poll.
4. Idempotent replays on already-succeeded transactions return the existing transaction record without charging twice.

---

## 3. End-to-End Payment Flow

```
Customer                HirrApp UI           CustomerCheckoutController     PaymentOrchestrator        Razorpay Adapter
   │                        │                            │                          │                         │
   │─── 1. Select Plan ────▶│                            │                          │                         │
   │    + Billing Interval  │── 2. POST /payment-order ─▶│                          │                         │
   │    + Coupon Code       │                            │── 3. createCheckoutOrder▶│                         │
   │                        │                            │                          │── Resolve Plan & Price  │
   │                        │                            │                          │── Apply Coupon Discount │
   │                        │                            │                          │── Insert Transaction    │
   │                        │                            │                          │   (ORDER_PENDING)       │
   │                        │                            │                          │── createOrder() ───────▶│
   │                        │                            │                          │◀── return order_id ─────│
   │                        │◀── 4. Return Order DTO ────│◀── return OrderResult ───│                         │
   │                        │    (orderId, keyId, etc.)  │                          │                         │
   │◀── 5. Open Modal ──────│                            │                          │                         │
   │    (Razorpay Checkout) │                            │                          │                         │
   │                        │                            │                          │                         │
   │─── 6. Complete Payment▶│                            │                          │                         │
   │    (Gets signature)    │── 7. POST /verify ────────▶│                          │                         │
   │                        │    (orderId, payId, sig)   │── 8. verifyAndActivate──▶│                         │
   │                        │                            │                          │── verifyPaymentSignature│
   │                        │                            │                          │   (HMAC-SHA256) ───────▶│
   │                        │                            │                          │◀── true/false ──────────│
   │                        │                            │                          │── If Valid:             │
   │                        │                            │                          │   Update Tx (SUCCEEDED) │
   │                        │                            │                          │   Activate Subscription │
   │                        │                            │                          │   Generate Invoice      │
   │                        │                            │                          │   Send Notifications    │
   │                        │◀── 9. PaymentVerifiedResp ─│◀── return Activation ────│                         │
   │◀── 10. Dashboard Active│                            │                          │                         │
```

---

## 4. Zero-Cost Discount Flow (100% Free / Coupon)
When a 100% discount coupon or free trial plan produces `finalPayableAmount == 0`:
1. Provider order creation is safely bypassed.
2. Transaction is recorded directly as `SUCCEEDED` with `provider = "INTERNAL"`.
3. The subscription is activated immediately.
4. No external provider modal is displayed to the user.
