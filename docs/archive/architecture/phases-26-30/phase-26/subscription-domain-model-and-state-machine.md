# Module 26 — Subscription Domain Model and State Machine

## 1. Domain Entities & State Machine Architecture

Module 26 establishes a formal lifecycle state model for HirrApp company subscriptions. The finite state machine prevents corrupted subscription records, protects revenue integrity, and maintains clear entitlements throughout transition periods (e.g. grace periods and end-of-period cancellations).

```mermaid
stateDiagram-v2
    [*] --> PENDING: Initial Order Created
    [*] --> TRIALING: Trial Plan Initiated
    [*] --> ACTIVE: Direct Payment Complete
    
    PENDING --> ACTIVE: Payment Confirmed
    PENDING --> CANCELLED: Payment Abandoned / Timed Out
    PENDING --> EXPIRED: Checkout Expired
    
    TRIALING --> ACTIVE: Trial Converted to Paid
    TRIALING --> CANCELLED: Customer Cancelled Trial
    TRIALING --> EXPIRED: Trial Ended Without Payment
    TRIALING --> PAST_DUE: Trial Conversion Payment Failed
    
    ACTIVE --> CANCEL_SCHEDULED: Cancel At Period End
    ACTIVE --> CANCELLED: Immediate Termination / Admin Void
    ACTIVE --> PAST_DUE: Renewal Charge Failed (Grace Period)
    ACTIVE --> SUSPENDED: Administrative / Policy Hold
    ACTIVE --> EXPIRED: Period Ended (No Auto-Renew)
    
    CANCEL_SCHEDULED --> ACTIVE: User Reverses Cancellation
    CANCEL_SCHEDULED --> CANCELLED: Immediate Cancellation Forced
    CANCEL_SCHEDULED --> EXPIRED: Period End Reached
    
    PAST_DUE --> ACTIVE: Retry Payment Succeeded
    PAST_DUE --> CANCELLED: User/Admin Terminates
    PAST_DUE --> EXPIRED: Dunning Grace Period Elapsed
    PAST_DUE --> SUSPENDED: Account Frozen
    
    SUSPENDED --> ACTIVE: Reinstated
    SUSPENDED --> CANCELLED: Terminated
    SUSPENDED --> EXPIRED: Term Lapsed
    
    CANCELLED --> [*]: Terminal State
    EXPIRED --> [*]: Terminal State
```

## 2. Transition Rules & Validity Matrix
Every state transition is checked by `SubscriptionStateMachine.validateTransition(currentStatus, targetStatus)`. Any attempt to perform an unauthorized jump throws `IllegalSubscriptionStateTransitionException` (HTTP 400 Bad Request).

| Current Status | Target Status | Allowed? | Business Meaning / Event |
| :--- | :--- | :---: | :--- |
| `PENDING` | `ACTIVE` | YES | Payment received; activates features. |
| `PENDING` | `CANCELLED` | YES | Checkout canceled or abandoned. |
| `TRIALING` | `ACTIVE` | YES | Trial converted to paid subscription. |
| `ACTIVE` | `CANCEL_SCHEDULED`| YES | Customer cancels at period end; remains entitled until `currentPeriodEnd`. |
| `ACTIVE` | `CANCELLED` | YES | Immediate cancellation; access terminates immediately. |
| `ACTIVE` | `PAST_DUE` | YES | Payment failure during recurring billing cycle. |
| `ACTIVE` | `EXPIRED` | YES | Subscription expired past period end without renewal. |
| `CANCEL_SCHEDULED` | `ACTIVE` | YES | Customer reverses cancellation; restores auto-renew. |
| `CANCEL_SCHEDULED` | `EXPIRED` | YES | Scheduled cancellation date arrived. |
| `PAST_DUE` | `ACTIVE` | YES | Dunning payment recovered. |
| `CANCELLED` | *any* | NO | Terminal state; renewal requires a fresh subscription record. |
| `EXPIRED` | *any* | NO | Terminal state for record. |

## 3. Entitlement Invariants
Entitlement validity is calculated server-side in `CompanySubscription.isEntitled()`:
- `ACTIVE` or `TRIALING`: Entitled while `currentPeriodEnd > now()`.
- `CANCEL_SCHEDULED`: Entitled while `currentPeriodEnd > now()` (allows customers to use what they already paid for).
- `PAST_DUE`: Subject to configurable grace-period policy.
- `CANCELLED`, `EXPIRED`, `SUSPENDED`: Entitlement is false; tenant automatically falls back to FREE tier.

