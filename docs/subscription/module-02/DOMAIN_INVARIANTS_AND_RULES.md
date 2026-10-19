# MODULE 02: DOMAIN INVARIANTS AND BUSINESS RULES

## 1. Overview

This document specifies the domain invariants, consistency boundaries, exception hierarchies, and transactional rules enforced across the HirrApp subscription and billing platform.

---

## 2. Invariant Matrix

| Rule ID | Aggregate | Rule Description | Enforced By | Exception Thrown |
|---|---|---|---|---|
| **INV-SUB-01** | `SubscriptionAggregate` | Customer reference must be non-null and have a positive ID | `SubscriptionAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-SUB-02** | `SubscriptionAggregate` | Plan ID must be positive and non-null | `SubscriptionAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-SUB-03** | `SubscriptionAggregate` | Billing period must not be null and end date must strictly succeed start date | `BillingPeriod.of(start, end)` | `InvalidDomainInvariantException` |
| **INV-SUB-04** | `SubscriptionAggregate` | Recurring price must be non-negative | `Money.of(...)`, `validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-SUB-05** | `SubscriptionAggregate` | Canceled subscription must have a non-null cancellation timestamp | `SubscriptionAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-SUB-06** | `SubscriptionAggregate` | Trial end date must not precede trial start date | `TrialPeriod.of(start, end)` | `InvalidDomainInvariantException` |
| **INV-SUB-07** | `SubscriptionAggregate` | Cross-tenant access is strictly prohibited | `SubscriptionAggregate.assertOwnership(tenantId, audience)` | `TenantMismatchException` |
| **INV-SUB-08** | `SubscriptionAggregate` | Terminated subscriptions (`CANCELED`, `EXPIRED`) cannot be reactivated or renewed | `SubscriptionAggregate.activate()`, `renew()` | `SubscriptionLifecycleException` |
| **INV-PLAN-01** | `SubscriptionPlanAggregate` | Plan code must be alphanumeric with optional dashes/underscores | `SubscriptionPlanAggregate.validateInvariants()` | `InvalidPlanConfigurationException` |
| **INV-PLAN-02** | `SubscriptionPlanAggregate` | Plan name must not be blank | `SubscriptionPlanAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-PLAN-03** | `SubscriptionPlanAggregate` | Plan price must be non-negative | `SubscriptionPlanAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-PLAN-04** | `SubscriptionPlanAggregate` | Trial period days must not be negative | `SubscriptionPlanAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-PLAN-05** | `SubscriptionPlanAggregate` | Archived plan cannot be reactivated or deactivated | `SubscriptionPlanAggregate.activate()`, `deactivate()` | `InvalidPlanConfigurationException` |
| **INV-TXN-01** | `PaymentTransactionAggregate` | Payment transaction amount must be strictly greater than zero | `PaymentTransactionAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-TXN-02** | `PaymentTransactionAggregate` | Transaction number cannot be blank | `PaymentTransactionAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-INV-01** | `InvoiceAggregate` | Invoice total amount must exactly equal subtotal + tax amount | `InvoiceAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-INV-02** | `InvoiceAggregate` | Invoice subtotal and tax amounts cannot be negative | `InvoiceAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-REF-01** | `RefundAggregate` | Refund requested amount must be strictly greater than zero | `RefundAggregate.validateInvariants()` | `InvalidDomainInvariantException` |
| **INV-REF-02** | `RefundAggregate` | Refund settled amount cannot exceed requested amount | `RefundAggregate.validateInvariants()` | `InvalidDomainInvariantException` |

---

## 3. Tenancy Isolation Rules

All subscription aggregate mutations and queries enforce strict multi-tenant boundary checks:
```java
// Assert that the calling principal matches the subscription customer context
subscription.assertOwnership(authenticatedTenantId, authenticatedAudience);
```
If an individual user attempts to access a company's subscription, or Company A attempts to modify Company B's subscription, a `TenantMismatchException` is thrown immediately, preventing unauthorized cross-tenant data access (IDOR protection).

---

## 4. Lifecycle Transition Rules

```
                      +-------------------+
                      |     TRIALING      |
                      +---------+---------+
                                |
             +------------------+------------------+
             |                                     |
             v                                     v
   +-------------------+                 +-------------------+
   |      ACTIVE       |<--------------->|  IN_GRACE_PERIOD  |
   +---------+---------+                 +---------+---------+
             |                                     |
             |                                     v
             |                           +-------------------+
             |                           |     PAST_DUE      |
             |                           +---------+---------+
             |                                     |
             +------------------+------------------+
                                |
             +------------------+------------------+
             |                                     |
             v                                     v
   +-------------------+                 +-------------------+
   | CANCEL_SCHEDULED  |                 |     CANCELED      |
   +---------+---------+                 +-------------------+
             |
             v
   +-------------------+
   |      EXPIRED      |
   +-------------------+
```

1. **Active & Grace Entitlement**: Subscriptions in `ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, and `IN_GRACE_PERIOD` have `isEntitled() == true`.
2. **Termination Finality**: Subscriptions in `CANCELED` or `EXPIRED` status cannot be reactivated or renewed directly; a new subscription order must be initiated.
3. **Scheduled vs Immediate Cancellation**: Scheduled cancellation keeps the subscription entitled until `billingPeriod.getEndDate()`, while immediate cancellation terminates entitlement immediately.
