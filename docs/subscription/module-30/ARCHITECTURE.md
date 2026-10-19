# Module 30: Usage Aggregation, Reset & Overage Policy Engine — Architecture

## 1. Architectural Mission
Module 30 transforms raw, immutable consumption events recorded in Module 28 into authoritative, subscription-aligned billing period summaries. It enforces deterministic period resets without erasing historical usage, carries forward eligible unused allowances under strict rollover policies, calculates overages with high-precision financial arithmetic, and coordinates reconciliation when late-arriving events or system discrepancies occur.

```mermaid
flowchart TD
    RawEvents["Module 28: Raw Consumption Ledger (billing_usage_records)"] --> AggEngine["Usage Aggregation Service (SUM, COUNT, MAX, LAST, UNIQUE_COUNT)"]
    SubSchedule["Subscription Entity (current_period_start / end)"] --> PeriodEngine["Usage Period Summary Service"]
    AggEngine --> PeriodEngine
    M29Quotas["Module 29: Quota Policies & Allowances"] --> PeriodEngine
    RolloverLedger["Rollover Ledger (billing_usage_rollovers)"] --> PeriodEngine
    
    PeriodEngine --> PeriodSummary["Period Summary (billing_usage_period_summaries)"]
    PeriodEngine --> CloseTrigger["Period Close Trigger (Manual or Hourly Scheduler)"]
    
    CloseTrigger --> CloseCalc["Atomic Period Closing & Summary Finalization"]
    CloseCalc --> RolloverCalc["Rollover Policy Engine (Cap & Expiry Evaluation)"]
    RolloverCalc --> NewRollover["Grant Active Rollover for Next Period"]
    
    CloseCalc --> OverageCalc["Overage Policy Engine (Qty, Unit Price, Rounding, Caps)"]
    OverageCalc --> OverageRecord["Audited Overage (billing_usage_overages)"]
    OverageRecord --> ApprovalCheck{"Requires Admin Approval?"}
    ApprovalCheck -- "Yes" --> PendingAppr["PENDING_APPROVAL"]
    ApprovalCheck -- "No" --> ReadyInvoice["CALCULATED / APPROVED"]
    
    ReadyInvoice --> InvOrch["Module 22: Invoice Orchestration Service"]
    InvOrch --> FinalInvoice["Authoritative Invoice & Line Items"]
    
    CloseCalc --> ResetCycle["Non-Destructive Reset: Initialize Next Cycle OPEN Period"]
```

## 2. Domain Pipeline Stages
1. **Authoritative Aggregation**: Live computation over `(billing_account_id, metric_key, period_start, period_end)` incorporating adjustments.
2. **Allowance Reconciliation**: Evaluates included plan allowance from Module 29 plus unexpired active rollover from previous cycles.
3. **Period Summary Persistence**: Durable lifecycle tracking (`OPEN` $\to$ `PROCESSING` $\to$ `CALCULATED` $\to$ `CLOSED` / `RECONCILIATION_REQUIRED`).
4. **Rollover Execution**: `max(0, effectiveAllowance - netUsage)` bounded by `max_rollover_quantity` and constrained by expiration periods.
5. **Overage Determination**: `max(0, netUsage - effectiveAllowance)` priced via `OveragePolicyEntity`.
6. **Non-Destructive Reset**: Never drops or truncates usage history. Finalizes closed records and provisions the next period's summary in `OPEN` state.
7. **Reconciliation & Auditing**: Detects late-arriving events falling inside closed periods, flags `RECONCILIATION_REQUIRED`, and supports preview/recalculation workflows.
