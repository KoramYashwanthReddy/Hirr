# Module 28 — Quota Model and Accounting Invariants

## 1. Overview

Usage quotas in HirrApp govern finite operational resources consumed during recruitment campaigns. To guarantee absolute financial and contractual integrity, the quota subsystem relies on formal accounting invariants that are enforced across both memory caches (Redis) and durable persistent storage (PostgreSQL).

---

## 2. Core Accounting Invariants

For any given company $T$, metered feature $F$, and billing period $P$:

### Invariant 1: Definition of Effective Usage
$$\text{effective\_usage} = \text{committed\_usage} + \text{active\_reserved\_usage}$$
* `committed_usage`: Total units irrevocably consumed and persisted to the immutable usage ledger.
* `active_reserved_usage`: Total units temporarily held by pending, in-flight operations whose reservation has neither committed, released, nor expired.

### Invariant 2: Capacity Ceiling (Strict Non-Negative Remaining Balance)
$$\text{effective\_usage} \le \text{quota\_limit}$$
$$\text{remaining\_units} = \max\left(0, \text{quota\_limit} - \text{effective\_usage}\right)$$
Under no circumstances may a reservation be granted if:
$$\text{effective\_usage} + \text{requested\_units} > \text{quota\_limit}$$

### Invariant 3: Conservation of In-Flight Units
Every granted reservation of quantity $Q$ must transition exactly once through one of three terminal states:
$$\text{RESERVED} \longrightarrow \begin{cases} 
\text{COMMITTED} & (\text{active\_reserved} \mathrel{-}= Q, \text{committed} \mathrel{+}= Q) \\
\text{RELEASED} & (\text{active\_reserved} \mathrel{-}= Q) \\
\text{EXPIRED} & (\text{active\_reserved} \mathrel{-}= Q)
\end{cases}$$
At all times, the sum of quantities across active reservation records equals `active_reserved_usage`:
$$\sum_{\substack{R \in \text{Reservations} \\ R.\text{status} = \text{'RESERVED'}}} R.\text{quantity} = P.\text{active\_reserved\_usage}$$

---

## 3. Database Schema Enforcing Accounting Invariants

PostgreSQL check constraints ensure data corruption is prevented at the database engine level:

```sql
CONSTRAINT chk_period_order CHECK (period_end > period_start),
CONSTRAINT chk_positive_limit CHECK (quota_limit >= 0),
CONSTRAINT chk_positive_committed CHECK (committed_usage >= 0),
CONSTRAINT chk_positive_reserved CHECK (active_reserved_usage >= 0)
```

Furthermore, unique constraints prevent duplicate period rows:
```sql
CONSTRAINT uk_recruitment_usage_period UNIQUE (company_id, feature_key, period_start)
```

---

## 4. Double-Entry Append-Only Usage Ledger

Every committed quota unit is registered in `recruitment_usage_ledgers`:
- `id`: Auto-incrementing primary key.
- `company_id`: Tenant identifier.
- `feature_key`: Feature identifier (e.g. `INTERVIEW_SCHEDULING`).
- `period_id`: Foreign key reference to the corresponding `recruitment_usage_periods`.
- `reservation_id`: Tracking identifier linking back to the pre-flight reservation.
- `delta_units`: Number of units consumed (always positive for consumption).
- `balance_after`: Cumulative committed usage after this transaction.
- `action`: Operation label (`COMMIT`, `ADJUSTMENT`, `REFUND`).
- `idempotency_key`: Optional idempotency token guaranteeing single execution.
- `created_at`: Immutable timestamp.

This append-only log provides complete forensic accountability and allows independent verification of `recruitment_usage_periods.committed_usage` at any time:
$$\text{committed\_usage} = \sum_{\text{Ledger Entries}} \text{delta\_units}$$

