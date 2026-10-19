# Module 12 — Checkout Lifecycle, State Machine & Expiration

## 1. Checkout State Machine

The checkout orchestration engine governs the lifecycle of `billing_checkout_sessions` through a strictly controlled state machine:

```
                            [ CREATED ]
                                 │
                     (Customer Confirms Terms)
                                 │
                                 ▼
                       [ PRICING_CONFIRMED ]
                          /             \
            (Zero Payable)               (Gateway Order Initiated)
                        /                 \
                       ▼                   ▼
                 [ COMPLETED ]     [ PAYMENT_PENDING ]
                                     /             \
                       (Crypto Verified)         (Timeout / Cancellation)
                                   /                 \
                                  ▼                   ▼
                           [ COMPLETED ]       [ EXPIRED / CANCELLED / FAILED ]
```

---

## 2. Permitted State Transitions

| From State | Trigger | To State | Actions Executed |
|---|---|---|---|
| `CREATED` | `initiatePayment` (Payable > 0) | `PAYMENT_PENDING` | Creates gateway order (`providerOrderId`), associates `PaymentTransactionEntity` |
| `CREATED` | `initiatePayment` (Payable == 0) | `COMPLETED` | Bypasses gateway, activates subscription, finalizes coupon, issues invoice |
| `CREATED` / `PAYMENT_PENDING` | Customer cancel | `CANCELLED` | Releases reserved coupon, records cancellation audit |
| `CREATED` / `PAYMENT_PENDING` | Expiration / Sweep | `EXPIRED` | Releases reserved coupon, marks session expired |
| `PAYMENT_PENDING` | `completeCheckout` (Valid Sig) | `COMPLETED` | Validates HMAC signature, marks TX succeeded, activates subscription, finalizes coupon |
| `PAYMENT_PENDING` | `completeCheckout` (Bad Sig) | `FAILED` | Rejects signature (SEC-01 fail closed), marks TX failed, releases coupon |
| `CANCELLED` / `EXPIRED` / `FAILED` | `retryCheckout` | `CREATED` (New) | Creates new session, re-evaluates plan price and coupons, links history |

---

## 3. Expiration & TTL Policy

- **Default TTL**: 30 minutes from creation (`expiresAt = createdAt + 30m`).
- **Expiration Invariant**: No checkout past its `expiresAt` timestamp may initiate a payment or complete verification.
- **Automated Sweeper (`processExpiredCheckouts`)**:
  - Scans `billing_checkout_sessions` for sessions where `status IN ('CREATED', 'PRICING_CONFIRMED', 'PAYMENT_PENDING') AND expires_at < NOW()`.
  - Transitions them to `EXPIRED`.
  - Re-releases associated coupon reservations back to global/per-customer pools via `couponService.releaseCouponReservation`.
