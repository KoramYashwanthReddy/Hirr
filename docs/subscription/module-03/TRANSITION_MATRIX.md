# HirrApp Subscription Platform — Module 03: Transition Matrix & Invariants

## 1. Authoritative Transition Matrix

The transition matrix is enforced in code by [`SubscriptionTransitionPolicy.isTransitionPermitted(from, to)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/service/SubscriptionTransitionPolicy.java).

| From State | To State | Permitted? | Condition / Rationale |
|---|---|---|---|
| **INCOMPLETE** | `ACTIVE` | **YES** | Authoritative initial payment confirmed |
| **INCOMPLETE** | `TRIALING` | **YES** | Trial granted during checkout |
| **INCOMPLETE** | `CANCELED` | **YES** | Customer abandons / aborts pending order |
| **INCOMPLETE** | `EXPIRED` | **YES** | Checkout order reservation timeout reached |
| **INCOMPLETE** | Any other | **NO** | Rejects invalid transitions |
| **TRIALING** | `ACTIVE` | **YES** | Trial converts into paid subscription |
| **TRIALING** | `CANCEL_SCHEDULED` | **YES** | Customer cancels trial at period end |
| **TRIALING** | `CANCELED` | **YES** | Customer cancels trial immediately |
| **TRIALING** | `EXPIRED` | **YES** | Trial expires without conversion |
| **TRIALING** | `SUSPENDED` | **YES** | Administrative/Security pause |
| **ACTIVE** | `CANCEL_SCHEDULED` | **YES** | Scheduled end-of-period cancellation |
| **ACTIVE** | `CANCELED` | **YES** | Immediate cancellation / Admin termination |
| **ACTIVE** | `IN_GRACE_PERIOD` | **YES** | Billing renewal payment fails (within grace days) |
| **ACTIVE** | `PAST_DUE` | **YES** | Billing renewal payment fails (grace elapsed) |
| **ACTIVE** | `EXPIRED` | **YES** | Period expires without renewal |
| **ACTIVE** | `SUSPENDED` | **YES** | Admin or compliance freeze |
| **CANCEL_SCHEDULED** | `ACTIVE` | **YES** | Revoke cancellation before period end |
| **CANCEL_SCHEDULED** | `CANCELED` | **YES** | Immediate cancellation overrides scheduled cancel |
| **CANCEL_SCHEDULED** | `EXPIRED` | **YES** | Scheduled period end reached |
| **CANCEL_SCHEDULED** | `SUSPENDED` | **YES** | Admin freeze |
| **IN_GRACE_PERIOD** | `ACTIVE` | **YES** | Retry payment succeeds (dunning recovery) |
| **IN_GRACE_PERIOD** | `PAST_DUE` | **YES** | Grace window expires without payment |
| **IN_GRACE_PERIOD** | `CANCELED` | **YES** | Customer cancels during grace period |
| **IN_GRACE_PERIOD** | `EXPIRED` | **YES** | Dunning exhausted |
| **IN_GRACE_PERIOD** | `SUSPENDED` | **YES** | Admin freeze |
| **PAST_DUE** | `ACTIVE` | **YES** | Outstanding invoice settled |
| **PAST_DUE** | `CANCELED` | **YES** | Manual cancellation or admin termination |
| **PAST_DUE** | `EXPIRED` | **YES** | Maximum dunning period exceeded |
| **PAST_DUE** | `SUSPENDED` | **YES** | Admin freeze |
| **SUSPENDED** | `ACTIVE` | **YES** | Admin review cleared (in good standing) |
| **SUSPENDED** | `PAST_DUE` | **YES** | Admin review cleared (unpaid balance pending) |
| **SUSPENDED** | `CANCELED` | **YES** | Admin terminates subscription |
| **CANCELED** | *Any* | **NO** | **Terminal state.** Requires new checkout order. |
| **EXPIRED** | *Any* | **NO** | **Terminal state.** Requires new checkout order. |
| *Current* | *Current* | **YES** | Idempotent no-op. |

---

## 2. Invariant Rules

1. **Terminal Integrity**: Once a subscription reaches `CANCELED` or `EXPIRED`, no transitions to `ACTIVE`, `TRIALING`, `PAST_DUE`, or any other state are permitted.
2. **Entitlement Rule**: Entitlements are allowed only if status is one of: `ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, or `IN_GRACE_PERIOD`.
3. **Billability Rule**: Automated renewals are permitted only for `ACTIVE` or `IN_GRACE_PERIOD` when `cancelAtPeriodEnd` is `false`.
