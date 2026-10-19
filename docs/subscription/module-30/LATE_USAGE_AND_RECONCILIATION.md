# Module 30: Late-Arriving Usage & Reconciliation

## 1. Late-Arriving Usage Policy
When an event arrives whose `eventTimestamp` belongs to an already `CLOSED` billing period:
1. The historical period is NOT silently mutated.
2. The period summary status is marked `RECONCILIATION_REQUIRED`.
3. An audited discrepancy is logged in `billing_usage_reconciliation_logs` with `discrepancyType = LATE_USAGE_DETECTED`.
4. Operational alerts are raised for administrative inspection.

## 2. Reconciliation Engine
1. **Inspection**:
   - Compares live aggregate totals against recorded period summaries.
   - Discrepancies are categorized (`LATE_USAGE_DETECTED`, `USAGE_COUNT_MISMATCH`, `ROLLOVER_MISMATCH`, `OVERAGE_MISMATCH`).
2. **Preview Before Mutation**:
   - `GET /api/v1/billing/admin/usage/periods/{id}/preview` generates a dry-run calculation showing `delta`, `recalculatedNetUsage`, `recalculatedOverage`, and `recalculatedRollover`.
3. **Controlled Resolution**:
   - `POST /api/v1/billing/admin/usage/reconciliation/{id}/resolve?action=RECALCULATE` performs atomic recalculation, updates period counters, records audit actor, and transitions status back to `CLOSED`.
