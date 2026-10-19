# MODULE 02: AGGREGATE DESIGN SPECIFICATION

## 1. Domain-Driven Design Architecture

Module 02 establishes explicit aggregate roots, value objects, domain invariants, and domain events to represent the core billing subsystem.

```
                           +-------------------------------+
                           |      CustomerReference        |
                           |  (Audience, ID, Name, Email)  |
                           +---------------+---------------+
                                           |
                                           v
+-------------------------------+  references   +-------------------------------+
|    SubscriptionPlanAggregate  |<--------------|     SubscriptionAggregate     |
|   (Root: Plan Catalog Item)   |               |   (Root: Customer Contract)   |
+-------------------------------+               +---------------+---------------+
               ^                                                |
               | limits                                         | generates
               v                                                v
+-------------------------------+               +-------------------------------+
|          PlanLimits           |               |       InvoiceAggregate        |
|  (Jobs, Searches, Seats)      |               |  (Root: Immutable Accounting) |
+-------------------------------+               +---------------+---------------+
                                                                |
                                                                | itemized by
                                                                v
                                                +-------------------------------+
                                                |       InvoiceLineItem         |
                                                |  (Description, Units, Taxes)  |
                                                +-------------------------------+
```

---

## 2. Aggregate Roots Specification

### 2.1 SubscriptionAggregate (`com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate`)
* **Role**: Primary aggregate root governing customer contract agreements, billing intervals, renewal status, and lifecycle state.
* **Fields**:
  * `id`: Unique identifier of the subscription.
  * `customer`: `CustomerReference` encapsulating tenant boundary and identity.
  * `planId`: Reference to the catalog plan offering.
  * `status`: `SubscriptionStatus` (`ACTIVE`, `TRIALING`, `PAST_DUE`, `IN_GRACE_PERIOD`, `CANCEL_SCHEDULED`, `CANCELED`, `EXPIRED`).
  * `billingPeriod`: Immutable `BillingPeriod` with validated start and end timestamps.
  * `trialPeriod`: Optional `TrialPeriod` with validated duration and expiration boundaries.
  * `currentPrice`: `Money` value object encapsulating recurring fee and ISO currency.
  * `autoRenew`: Boolean flag indicating renewal preference.
  * `gracePeriodEndDate`: Timestamp tracking payment grace period expiry.
  * `retryCount`: Integer counter for payment recovery attempts.
* **Operations**:
  * `activate(LocalDateTime)`: Transitions to `ACTIVE` state, clears retries, and registers `SubscriptionActivatedEvent`.
  * `cancel(String, boolean, LocalDateTime)`: Performs immediate termination (`CANCELED`) or schedules termination at end-of-period (`CANCEL_SCHEDULED`), recording `SubscriptionCanceledEvent`.
  * `renew(BillingPeriod, Money)`: Advances billing cycle, updates recurring fee, and registers `SubscriptionRenewedEvent`.
  * `recordPaymentFailure(String, LocalDateTime)`: Tracks retries, transitions to `IN_GRACE_PERIOD` or `PAST_DUE`.
  * `recordPaymentSuccess()`: Recovers subscription from past due or grace status back to `ACTIVE`.
  * `assertOwnership(Long, PlanAudience)`: Strictly prevents cross-tenant access.

---

### 2.2 SubscriptionPlanAggregate (`com.hyrrapp.modules.billing.domain.model.SubscriptionPlanAggregate`)
* **Role**: Aggregate root governing plan definitions, audience targeting, billing intervals, price schedules, and entitlement limits.
* **Fields**:
  * `id`: Unique identifier of the plan.
  * `code`: Unique, immutable alphanumeric business code (e.g. `GROWTH_MONTHLY`).
  * `name`: Display name.
  * `audience`: Targeted customer segment (`COMPANY` vs `INDIVIDUAL_USER`).
  * `billingInterval`: Interval frequency (`MONTHLY`, `QUARTERLY`, `ANNUAL`).
  * `price`: Non-negative `Money` value object.
  * `trialPeriodDays`: Free trial duration in days.
  * `limits`: Strongly-typed `PlanLimits` defining quota boundaries.
  * `status`: Plan lifecycle status (`DRAFT`, `ACTIVE`, `INACTIVE`, `ARCHIVED`).
* **Operations**:
  * `activate()`: Activates an inactive plan for purchase.
  * `deactivate()`: Hides plan from new subscribers while maintaining grandfathered plans.
  * `archive()`: Permanently archives plan, disallowing future status modifications.
  * `updatePresentation(...)`: Updates display name, description, and UI display order.
  * `updatePricing(Money)`: Updates price schedule with validation against negative amounts.

---

### 2.3 PaymentTransactionAggregate (`com.hyrrapp.modules.billing.domain.model.PaymentTransactionAggregate`)
* **Role**: Aggregate root representing a discrete monetary transaction attempt via an external payment provider (Razorpay, Stripe, etc.).
* **Fields**:
  * `id`: Transaction identifier.
  * `transactionNo`: Unique business transaction reference.
  * `customer`: `CustomerReference`.
  * `amount`: Non-negative, positive `Money` value object.
  * `provider`: Gateway provider (`RAZORPAY`, `STRIPE`, `MANUAL`).
  * `providerOrderId`, `providerPaymentId`, `providerSignature`: Cryptographic verification data.
  * `status`: `TransactionStatus` (`PENDING`, `PROCESSING`, `SUCCEEDED`, `FAILED`, `REFUNDED`).
* **Operations**:
  * `markSuccess(String, String, String)`: Sets status to `SUCCEEDED` and registers `PaymentSucceededDomainEvent`.
  * `markFailed(String, String)`: Sets status to `FAILED` and captures error response.
  * `markRefunded()`: Transitions transaction state to `REFUNDED`.

---

### 2.4 InvoiceAggregate (`com.hyrrapp.modules.billing.domain.model.InvoiceAggregate`)
* **Role**: Aggregate root representing issued tax invoices and financial accounting records.
* **Fields**:
  * `invoiceNumber`: Unique serial invoice code.
  * `customer`: `CustomerReference`.
  * `subtotal`, `taxAmount`, `totalAmount`: `Money` value objects ensuring mathematical consistency.
  * `taxRate`: Decimal tax percentage (e.g. 18.00% GST).
  * `lineItems`: List of `InvoiceLineItem` objects.
  * `status`: `InvoiceStatus` (`DRAFT`, `ISSUED`, `PAID`, `VOID`, `UNCOLLECTIBLE`).
* **Operations**:
  * `addLineItem(InvoiceLineItem)`: Appends line item and recalculates subtotal, tax, and total.
  * `markPaid()`: Marks invoice status as `PAID`.
  * `voidInvoice(String)`: Voids invoice for billing adjustments.
  * `emitIssuedEvent()`: Emits `InvoiceIssuedDomainEvent`.

---

### 2.5 RefundAggregate (`com.hyrrapp.modules.billing.domain.model.RefundAggregate`)
* **Role**: Aggregate root representing refund requests and fulfillment cycles.
* **Fields**:
  * `refundNo`: Unique refund identifier.
  * `transactionId`: Foreign reference to parent `PaymentTransactionAggregate`.
  * `requestedAmount`: Requested `Money` amount (> 0).
  * `refundedAmount`: Settled `Money` amount (must not exceed `requestedAmount`).
  * `status`: `RefundStatus` (`REQUESTED`, `PENDING_APPROVAL`, `PROCESSING`, `SUCCEEDED`, `FAILED`, `CANCELLED`).
* **Operations**:
  * `approve()`: Transitions to `PROCESSING`.
  * `completeRefund(String, Money)`: Transitions to `SUCCEEDED` upon provider confirmation.
  * `failRefund(String)`: Transitions to `FAILED` with failure rationale.
  * `cancelRefund(String)`: Cancels request before gateway submission.

---

## 3. Value Objects Specification

1. **`Money`**:
   * Encapsulates `BigDecimal amount` and `String currency`.
   * Enforces 2 decimal places with `RoundingMode.HALF_UP`.
   * Rejects negative amounts on construction.
   * Prevents cross-currency arithmetic (`add`, `subtract`, `multiply`, `compareTo`).

2. **`BillingPeriod`**:
   * Encapsulates `LocalDateTime startDate` and `endDate`.
   * Strictly validates that `endDate` is strictly after `startDate`.
   * Provides `contains(LocalDateTime)` and `isExpired(LocalDateTime)`.

3. **`TrialPeriod`**:
   * Encapsulates trial boundaries and duration in days.
   * Validates that `endDate` cannot precede `startDate`.
   * Provides `isActive(LocalDateTime)` and `isExpired(LocalDateTime)`.

4. **`PlanLimits`**:
   * Strongly-typed quotas for active job postings, candidate searches, and team seats.
   * Supports `UNLIMITED` constants.
   * Auto-derives fallback defaults based on tier keywords (`ENTERPRISE`, `PROFESSIONAL`, `STARTER`, `FREE`).

5. **`CustomerReference`**:
   * Encapsulates customer identity across `COMPANY` and `INDIVIDUAL_USER` subscriber types.
   * Enforces non-null, positive customer identifiers.
   * Exposes `matches(Long tenantId, PlanAudience audience)` for tenant isolation checks.

6. **`InvoiceLineItem`**:
   * Immutable representation of a billing invoice line item.
   * Validates non-empty description, positive quantity, and non-negative tax rate.
   * Automatically computes line subtotal, tax amount, and total.
