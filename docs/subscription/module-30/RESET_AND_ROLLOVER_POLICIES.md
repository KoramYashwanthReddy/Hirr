# Module 30: Reset & Rollover Policies

## 1. Non-Destructive Reset Guarantee
HirrApp strictly forbids destructive resets (such as resetting database counters to zero or deleting historical events).
- Raw consumption records in `billing_usage_records` are permanently immutable.
- Period summaries in `billing_usage_period_summaries` record finalized status (`CLOSED`).
- A new summary is provisioned for the next period in `OPEN` status.
- Resets are strictly idempotent: re-invoking `closePeriod` for an already-closed period returns the existing summary without duplicating rollover or overage calculations.

## 2. Rollover Policy & Ledger Mechanics
When enabled on an account or plan:
1. **Unused Calculation**:
   $$\text{Unused Allowance} = \max(0, \text{Total Effective Allowance} - \text{Net Consumed Usage})$$
2. **Cap Enforcement**:
   $$\text{Granted Rollover} = \min(\text{Unused Allowance}, \text{maxRolloverQuantity})$$
3. **Expiration**:
   - Stored in `billing_usage_rollovers` with `status = ACTIVE` and `expires_at`.
   - Stale rollovers are transitioned to `EXPIRED` status via scheduled evaluation.
4. **Idempotency Protection**:
   - Unique constraint `uq_usage_rollover_source (billing_account_id, metric_key, source_period_start, source_period_end)` strictly prevents duplicate rollovers on retried jobs.
