# MODULE 46: SUBSCRIPTION LIFECYCLE & STATE TRANSITIONS

**System:** HirrApp Billing Platform  
**Component:** `SubscriptionLifecycleManager` / `SubscriptionPlanChangeService`  
**Status:** Authoritative Specification  

---

## 1. Subscription State Machine

Subscriptions transition through explicit, validated states to manage customer access, renewal commitments, and entitlement bounds.

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: Initial Purchase Verified
    [*] --> TRIALING: Trial Granted (if configured)
    TRIALING --> ACTIVE: Converted via Paid Order
    TRIALING --> EXPIRED: Trial Ended without Payment
    
    ACTIVE --> ACTIVE: Successful Periodic Renewal
    ACTIVE --> ACTIVE: Immediate Upgrade Completed
    ACTIVE --> CANCEL_SCHEDULED: Customer Requests Cancellation
    ACTIVE --> PAST_DUE: Renewal Payment Failed (Dunning Cycle)
    
    CANCEL_SCHEDULED --> ACTIVE: Reactivated Prior to Expiry
    CANCEL_SCHEDULED --> EXPIRED: Period End Reached
    
    PAST_DUE --> ACTIVE: Retry Succeeded / Payment Recovered
    PAST_DUE --> SUSPENDED: Max Dunning Retries Exhausted (Grace Period)
    
    SUSPENDED --> ACTIVE: Manual Intervention / Outstanding Paid
    SUSPENDED --> EXPIRED: Final Cancellation
    
    EXPIRED --> [*]
```

---

## 2. Transition Specifications

| Current State | Target State | Trigger / Event | Preconditions | Financial & Entitlement Consequence |
|---|---|---|---|---|
| *None* / `EXPIRED` | `ACTIVE` | `payment.succeeded` | Gateway signature verified, internal order matched. | Plan entitlements provisioned immediately; renewal date set to `now() + 1 month/year`. |
| `ACTIVE` | `ACTIVE` | Upgrade Request | Valid target plan, net proration calculated and settled. | Previous unused period credited; new higher limits active immediately; renewal anchor updated. |
| `ACTIVE` | `CANCEL_SCHEDULED` | Customer Cancel | User possesses `COMPANY_OWNER` or account ownership. | Auto-renewal disabled; existing paid entitlements preserved until `renewalDate`. |
| `CANCEL_SCHEDULED` | `ACTIVE` | Reactivate | Before `scheduledCancellationAt` / `renewalDate`. | Auto-renewal re-enabled; scheduled cancellation timestamp cleared. |
| `ACTIVE` | `PAST_DUE` | Renewal Charge Failed | Provider returns insufficient funds/card expired. | Enters dunning cycle (3 retry attempts over 7 days); customer notified; access temporarily maintained. |
| `PAST_DUE` | `SUSPENDED` | Dunning Exhausted | 3 failed retry attempts and grace period elapsed. | Paid feature access blocked; job creation disabled; existing public listings kept read-only. |
| `CANCEL_SCHEDULED` / `SUSPENDED` | `EXPIRED` | Period End Elapsed | System scheduler evaluates `renewalDate <= now()`. | Subscription terminated; company falls back to canonical Free tier (1 posting allowance, 1 active job). |

---

## 3. Concurrency & Protection Rules

1. **No Frontend Direct Status Changes:** Frontend requests cannot alter `SubscriptionEntity.status` directly. Transitions are exclusively triggered by backend services upon validated payments or authenticated business workflows.
2. **Double-Purchase Prevention:** An active subscription cannot be re-purchased for the same workspace. Upgrades and downgrades must route through `SubscriptionPlanChangeService`.
3. **Downgrade Safety:** Downgrading never deletes jobs, candidates, or application records. If active usage exceeds target plan limits, the customer is prompted to pause or archive surplus jobs before the downgrade executes.
