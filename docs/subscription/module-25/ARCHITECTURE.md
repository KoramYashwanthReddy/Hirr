# MODULE 25: CREDIT LEDGER, ADJUSTMENTS & FINANCIAL RECONCILIATION ENGINE
## High-Level Architecture & Domain Specifications

---

### 1. Executive Summary

Module 25 establishes a centralized, double-entry financial ledger, customer credit balance projection engine, and automated financial reconciliation subsystem within the HirrApp enterprise billing platform.

Financial accuracy is paramount in enterprise SaaS:
1. **Financial Immutability**: Historical financial entries are strictly immutable. Correction of errors requires explicit, traceable compensating reversal entries.
2. **Authoritative Ledger vs. Projections**: The customer credit balance is a materialized projection derived from committed ledger movements, synchronized transactionally with database-level pessimistic write locking (`SELECT ... FOR UPDATE`).
3. **Dual-Control Segregation of Duties**: Financial adjustments require explicit approval workflows where the requestor cannot approve their own adjustment.
4. **Evidence-Based Reconciliation**: Discrepancies between external provider payments, refunds, finalized invoices, and internal ledger postings are detected automatically, categorized by severity, and resolved via deterministic, auditable remediation workflows.

---

### 2. Architecture & Domain Boundaries

```mermaid
graph TD
    A[Payment / Refund / Invoice Event] -->|Record Transaction| B(FinancialLedgerPostingService)
    C[Customer Checkout / Invoice] -->|Apply Credit| D(CreditBalanceService)
    D -->|Pessimistic Lock & Validate| B
    E[Support / Finance Admin] -->|Request Adjustment| F(FinancialAdjustmentService)
    G[Senior Finance Operator] -->|Approve / Reject (Segregation of Duties)| F
    F -->|On Approval| B
    B --> H[(billing_financial_ledger_entries)]
    B --> I[(billing_account_credit_balances)]
    F --> J[(billing_financial_adjustments)]
    K[Reconciliation Scheduler / Admin] -->|Scan & Detect| L(FinancialReconciliationService)
    L --> H
    L --> I
    L --> M[(billing_reconciliation_discrepancies)]
    L -->|Deterministic Remediation| B
```

#### Core Components:
1. **Financial Ledger Posting Service (`FinancialLedgerPostingService`)**:
   - Posts atomic, immutable entries into `billing_financial_ledger_entries`.
   - Maintains signed amounts (`+` for credits, `-` for debits) and resulting balance snapshots.
   - Enforces unique posting identity constraints (`idempotency_key`) to prevent duplicate transactions.
2. **Customer Credit Balance Engine (`CreditBalanceService`)**:
   - Queries real-time authoritative balances and paginated ledger history.
   - Orchestrates credit application during subscription checkout or invoice settlement.
   - Prevents double-spend and race conditions via `@Version` optimistic checks and `PESSIMISTIC_WRITE` database locks.
3. **Financial Adjustments & Reversals (`FinancialAdjustmentService`)**:
   - Supports Goodwill Credits, Billing Corrections, Tax Adjustments, Dispute Settlements, and Manual Debits.
   - Enforces segregation of duties: requestor cannot approve their own request.
   - Executes non-destructive reversals via linked compensating ledger entries.
4. **Financial Reconciliation Engine (`FinancialReconciliationService`)**:
   - Integrates with HirrApp's reconciliation framework (`DiscrepancyCategory.FINANCIAL_LEDGER`).
   - Detects unposted payments, unposted refunds, balance projection drift, and negative balances.
   - Provides safe, idempotent remediation actions.

---

### 3. Tenant Isolation & Security Controls

- **IDOR Defense**: All customer-facing credit endpoints require `billingOwnershipGuard.assertCanAccessBillingAccount` ensuring users and company admins only access authorized financial accounts.
- **Role-Based Access Control**:
  - Customer endpoints: `isAuthenticated()` with ownership assertion.
  - Adjustment and ledger queries: `hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')`.
  - Reversals and reconciliation repairs: restricted to senior finance roles.
- **Sensitive Data Masking**: No raw payment tokens, CVVs, or gateway credentials are saved in ledger or discrepancy records.

---

### 4. Monetary Precision & Currency Integrity

- All financial amounts are stored as PostgreSQL `NUMERIC(15, 2)` and mapped to Java `BigDecimal` with explicit scale 2 and `RoundingMode.HALF_UP`.
- Currencies are standardized ISO-4217 uppercase strings.
- Currency mixing is strictly prevented: applying credit in a mismatched currency throws an immediate `IllegalArgumentException`.
