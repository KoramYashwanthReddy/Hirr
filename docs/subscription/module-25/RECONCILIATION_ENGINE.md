# FINANCIAL RECONCILIATION ENGINE SPECIFICATION
## Module 25: Automated Discrepancy Detection & Remediation Architecture

---

### 1. Reconciliation Scope & Objectives

The Financial Reconciliation Engine detects inconsistencies between:
1. External payment transactions confirmed by gateways and internal financial ledger postings.
2. Provider-confirmed refunds and corresponding reversal/credit ledger postings.
3. Materialized account credit balances and the authoritative sum of historical ledger movements.
4. Finalized invoice totals and corresponding settlement postings.

All discrepancies are persisted into `billing_reconciliation_discrepancies` with category `DiscrepancyCategory.FINANCIAL_LEDGER`.

---

### 2. Discrepancy Detection Rules

| Rule Identifier | Discrepancy Type | Severity | Detection Logic | Expected vs. Actual |
| :--- | :--- | :--- | :--- | :--- |
| `UNPOSTED_PAYMENT` | `PAYMENT_LEDGER_MISMATCH` | `CRITICAL` | `PaymentTransactionEntity.status == SUCCESS` but no `FinancialLedgerEntryEntity` exists with `source_transaction_type = 'PAYMENT'` and `source_transaction_id = txn.transactionReference` | Expected: `POSTED`, Actual: `MISSING_LEDGER_ENTRY` |
| `UNPOSTED_REFUND` | `REFUND_MISMATCH` | `HIGH` | `RefundEntity.status == COMPLETED` but no corresponding `REFUND_CONFIRMED` ledger entry exists | Expected: `POSTED`, Actual: `MISSING_LEDGER_ENTRY` |
| `BALANCE_DRIFT` | `BALANCE_MISMATCH` | `HIGH` | Materialized `AccountCreditBalanceEntity.availableBalance` does not equal `sumSignedAmount(accountId, currency, CUSTOMER_CREDIT)` | Expected: `<authoritative_sum>`, Actual: `<cached_balance>` |
| `NEGATIVE_BALANCE` | `BALANCE_MISMATCH` | `CRITICAL` | Materialized `availableBalance < 0.00` | Expected: `>= 0.00`, Actual: `<negative_amount>` |

---

### 3. Safe Deterministic Remediation Workflow

Remediation is evidence-based and idempotent. The system never fabricates transactions or modifies committed ledger rows:

1. **Unposted Payment Remediation**:
   - Locates the verified `PaymentTransactionEntity`.
   - Posts a missing `CASH_CLEARING` ledger entry with idempotency key `RECON-FIX-PAY-<txnRef>`.
   - Marks the discrepancy as `RESOLVED` with actor provenance.
2. **Unposted Refund Remediation**:
   - Locates the confirmed `RefundEntity`.
   - Posts a missing `REFUND_CONFIRMED` ledger entry with idempotency key `RECON-FIX-REF-<refRef>`.
   - Marks the discrepancy as `RESOLVED`.
3. **Balance Drift Remediation**:
   - Computes the authoritative `sumSignedAmount` from immutable ledger rows.
   - Updates `AccountCreditBalanceEntity.availableBalance` with row-level locking to match the authoritative sum.
   - Marks the discrepancy as `RESOLVED`.
