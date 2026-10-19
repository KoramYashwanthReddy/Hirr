# RECURRING PAYMENT & PROVIDER INTEGRATION

## Module 17 — HirrApp Subscription Platform

---

## 1. Provider Adapter Architecture

HirrApp integrates with payment gateways through the `PaymentProviderAdapter` architecture (Module 11).

In Module 17, `RecurringPaymentExecutionService` delegates recurring charge execution:
- Provider Type: `RAZORPAY`
- Provider Idempotency: Each charge attempt uses an immutable idempotency key:
  ```
  REN-{renewalOccurrenceRef}-att-{attemptCount}
  ```
  This ensures that gateway retries for attempt #1 never create a duplicate charge if retried.

---

## 2. Customer Consent & Authorization

### 2.1 Consent Status Verification
Before any charge request is dispatched, `SubscriptionRenewalServiceImpl` checks:
```java
if (sub.getRecurringConsentStatus() != null && "REVOKED".equalsIgnoreCase(sub.getRecurringConsentStatus())) {
    renewal.setStatus(RenewalStatus.PAYMENT_REQUIRED);
    renewal.setFailureCategory(RenewalFailureCategory.CONSENT_REVOKED);
    ...
}
```
If consent has been revoked by the customer:
- No charge attempt is made to the gateway.
- The renewal is flagged as `PAYMENT_REQUIRED`.
- The subscription enters `IN_GRACE_PERIOD`, and the customer is notified to authorize payment or update their payment method.

### 2.2 Payment Method Token / Mandate
- Stored on `SubscriptionEntity` as `storedPaymentMethodId` (card token) and `recurringMandateId` (UPI / e-mandate registration).
- Sensitive credentials (CVV, full card number) are never stored in the database.

---

## 3. Cryptographic Verification & Fail-Closed Gatekeeping

All completed renewal payments generate a `PaymentTransactionEntity`:
- `status`: `TransactionStatus.SUCCEEDED`
- `verificationOutcome`: `VERIFIED_SUCCESS`
- `verificationMethod`: `HMAC_SHA256`

Integration with Module 13 ensures that unverified transactions or simulated statuses cannot advance a subscription billing period or extend entitlements.
