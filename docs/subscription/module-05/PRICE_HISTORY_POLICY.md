# HirrApp Subscription Platform — Module 05: Price History Policy

## 1. Overview & Policy Directives

In accordance with enterprise accounting standards, GAAP/IFRS principles, and anti-fraud regulations, commercial pricing records must never be destroyed, overwritten, or silently modified. The HirrApp **Price History Policy** dictates how prices are created, scheduled, superseded, and queried across their lifecycle.

---

## 2. Price Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : Immediate Price Change
    [*] --> SCHEDULED : Future-dated Price Change
    
    SCHEDULED --> ACTIVE : activateScheduledPrices() / Due Date Arrived
    SCHEDULED --> CANCELLED : cancelScheduledPrice()
    
    ACTIVE --> SUPERSEDED : Replacement Price Created / Activated
    
    SUPERSEDED --> [*]
    CANCELLED --> [*]
```

### 2.1 State Definitions
- **`ACTIVE`**: The currently authoritative price for all new subscription checkouts and evaluations for the plan/currency/interval tuple.
- **`SCHEDULED`**: A price configured to become effective at a specific future timestamp (`effectiveStartDate > now`). Not applicable to current checkouts until activation.
- **`SUPERSEDED`**: A historical price that has been replaced by a newer active price. Remains permanently queryable for historical evaluations, contract audits, and analytics.
- **`CANCELLED`**: A scheduled price that was revoked prior to its effective activation date. Preserves administrative cancellation notes.

---

## 3. Supersession Rules & Audit Trail

1. **Non-Destructive Transition**:
   - When a new price becomes `ACTIVE`, any existing `ACTIVE` record for that specific `(plan_id, currency, billing_interval)` is updated:
     - `status = SUPERSEDED`
     - `effective_end_date = new_price.effective_start_date`
   - The new `ACTIVE` record explicitly points to the prior price:
     - `superseded_price_id = prior_price.id`
2. **Deterministic History Graph**:
   - Tracing backwards via `superseded_price_id` yields a complete, unbroken directed chain of historical prices from inception to the present day.
3. **Audit Attribution**:
   - Every price creation, supersession, activation, and cancellation writes an immutable entry into `billing_audit_logs` capturing:
     - `eventType`: `PRICE_CREATED`, `PRICE_SUPERSEDED`, `PRICE_SCHEDULED_ACTIVATED`, `PRICE_SCHEDULED_CANCELLED`
     - `performedBy`: Authenticated administrative user principal (never defaulted or forged).
     - `reason`: Mandatory business justification provided in the price change request.
     - `metadata`: JSON payload recording old vs new amounts, currency, intervals, and timestamps.
