# Module 07 — Database Schema & Migration Notes

## 1. Migration Strategy
All database modifications are non-destructive and backward-compatible, registered in `schema.sql` (Section 45.4).

---

## 2. DDL Executed (Section 45.4)
```sql
-- ============================================================
-- 45.4 FLEXIBLE BILLING INTERVAL & SCHEDULE ENGINE (MODULE 07)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS interval_unit VARCHAR(30)^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS interval_count INT DEFAULT 1^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS billing_anchor_day INT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS current_period_start TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS current_period_end TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS last_successful_renewal_date TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_sub_renewal_status ON billing_subscriptions (status, next_billing_date, auto_renew)^^^
```

---

## 3. Backward Compatibility & Legacy Fallback
For legacy subscriptions where the new columns are `NULL`, `SubscriptionEntity` provides zero-interruption effective getters:
- `getEffectiveIntervalUnit()`: Returns `intervalUnit` if present; otherwise derives from `billingInterval.getUnit()`; default `MONTH`.
- `getEffectiveIntervalCount()`: Returns `intervalCount` if present; otherwise derives from `billingInterval.getCount()`; default `1`.
- `getEffectiveAnchorDay()`: Returns `billingAnchorDay` if present; otherwise derives from `startDate.getDayOfMonth()`; default `1`.
- `getEffectiveCurrentPeriodStart()`: Returns `currentPeriodStart` if present; fallback to `startDate`.
- `getEffectiveCurrentPeriodEnd()`: Returns `currentPeriodEnd` if present; fallback to `nextBillingDate` or `renewalDate`.

Existing records require zero data mutation and operate with 100% fidelity.
