# FINANCIAL LEDGER & POSTING RULES SPECIFICATION
## Module 25: Financial Invariants, Directionality, and Balance Mechanics

---

### 1. Ledger Model & Account Classifications

The HirrApp financial ledger is an immutable journal recording economic movements across billing accounts, payments, invoices, refunds, and adjustments.

#### Account Categories (`FinancialLedgerAccountCategory`):
| Category | Semantic Meaning | Direction Behavior |
| :--- | :--- | :--- |
| `CUSTOMER_CREDIT` | Customer wallet / available credits | CREDIT increases balance (+), DEBIT decreases balance (-) |
| `RECEIVABLES` | Invoiced amounts due from customers | DEBIT increases receivable (+), CREDIT reduces receivable (-) |
| `CASH_CLEARING` | Confirmed gateway inflows awaiting settlement | DEBIT represents cash received (+), CREDIT represents refund/reversal (-) |
| `REVENUE` | Earned software subscription revenue | CREDIT recognizes revenue (+), DEBIT reduces revenue (-) |
| `REFUND_LIABILITY` | Pending or confirmed refund obligations | CREDIT creates liability (+), DEBIT satisfies liability (-) |
| `TAX_LIABILITY` | Statutory taxes collected for remit | CREDIT increases tax liability (+), DEBIT reduces tax liability (-) |

---

### 2. Posting Rules & Idempotency Invariants

Every financial movement posted through `FinancialLedgerPostingService.postEntry` must satisfy the following invariants:

1. **Non-Zero Positive Magnitude**:
   - `amount` must be strictly positive (`> 0.00`).
   - The sign is determined by `direction`: `signedAmount = (direction == CREDIT ? amount : -amount)`.
2. **Posting Identity (Idempotency Key)**:
   - A unique `idempotency_key` (e.g., `PAY-POST-<txnRef>`, `INV-SETTLE-<invRef>`, `ADJ-POST-<adjRef>`) is mandatory.
   - Re-delivering the same financial event returns the existing `FinancialLedgerEntryEntity` idempotently without creating duplicate ledger rows or modifying balances.
3. **Immutability Principle**:
   - Once inserted, financial ledger entries cannot be updated (`UPDATABLE = FALSE`) or deleted.
   - Any financial modification or rollback requires a `REVERSAL` entry linking to `reversal_of_entry_id` with an opposite direction.
4. **Authoritative Balance Synchronization**:
   - Customer credit balance projections (`billing_account_credit_balances`) are updated inside the same transactional boundary using pessimistic locking (`SELECT ... FOR UPDATE`).
   - Lifetime counters (`lifetime_granted`, `lifetime_consumed`, `lifetime_refunded`) are maintained concurrently.

---

### 3. Credit Application Mechanics

When a customer or enterprise client applies wallet credits towards an invoice or checkout session:
1. **Ownership Assertion**: `BillingOwnershipGuard` validates that the caller owns or administers the billing account.
2. **Currency Consistency**: Credit currency must match the target account's default billing currency. Cross-currency spending without explicit conversion is rejected.
3. **Pessimistic Balance Verification**:
   - The engine locks the balance row via `AccountCreditBalanceRepository.findByBillingAccountIdAndCurrencyForUpdate`.
   - If `appliedAmount > availableBalance`, an `InsufficientCreditBalanceException` is thrown.
   - The applied amount is deducted from `availableBalance` and added to `lifetimeConsumed`.
4. **Debit Ledger Movement**:
   - A `CREDIT_APPLIED` entry with direction `DEBIT` is recorded with `balanceAfter` matching the new available balance.
   - Transaction reference (invoice number, checkout session ID) is stored in `source_transaction_id`.
