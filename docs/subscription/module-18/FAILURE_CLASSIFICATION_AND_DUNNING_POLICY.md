# FAILURE CLASSIFICATION & DUNNING POLICY SPECIFICATION

## Module 18 — Failed Payment, Dunning & Recovery Engine

---

## 1. Normalized Failure Categories

The centralized `PaymentFailureClassifier` inspects payment provider responses, HTTP statuses, decline codes, and internal renewal exceptions to categorize every payment failure into one of 12 normalized categories:

| Category | Retryable | Customer Action Required | Unknown Outcome | Next Action | Description |
|---|:---:|:---:|:---:|:---:|---|
| `CONFIRMED_PAYMENT_DECLINED` | Yes | No | No | `RETRY` | Explicit decline by card issuer or bank. |
| `INSUFFICIENT_FUNDS` | Yes | No | No | `RETRY` | Insufficient account balance. Retryable after delay. |
| `PAYMENT_METHOD_EXPIRED` | No | Yes | No | `UPDATE_PAYMENT_METHOD` | Card or mandate expired. Customer must update. |
| `PAYMENT_METHOD_REVOKED` | No | Yes | No | `UPDATE_PAYMENT_METHOD` | Mandate or authorization revoked by customer. |
| `CUSTOMER_ACTION_REQUIRED` | No | Yes | No | `CUSTOMER_AUTHENTICATION` | 3D-Secure, OTP, or mobile banking step-up needed. |
| `PROVIDER_TEMPORARY_FAILURE` | Yes | No | No | `RETRY` | Provider gateway timeout or 503 maintenance. |
| `PROVIDER_RATE_LIMITED` | Yes | No | No | `RETRY` | Provider rate limit exceeded. Retry with backoff. |
| `UNKNOWN_PAYMENT_OUTCOME` | No | No | Yes | `RECONCILE` | Socket timeout, read timeout, network disconnect. |
| `PAYMENT_VERIFICATION_FAILED` | No | Yes | No | `UPDATE_PAYMENT_METHOD` | Signature or cryptographic verification mismatch. |
| `INTERNAL_PROCESSING_FAILURE` | Yes | No | No | `RETRY` | Local DB transient deadlocks or worker issue. |
| `PERMANENTLY_UNRECOVERABLE` | No | No | No | `NONE` | Fraud block, stolen card, invalid currency. |
| `OTHER_PROVIDER_FAILURE` | Yes | No | No | `RETRY` | Unclassified generic provider failure. |

---

## 2. Dunning Policy Configuration & Mathematical Rules

### Exponential Backoff with Jitter Formula

Retry intervals are computed dynamically using:
$$\text{delaySeconds} = \min\left(\text{initialDelay} \times \text{backoffFactor}^{\text{attempt} - 1}, \text{maxDelay}\right) + \text{jitter}$$

Where:
- `initialDelay`: 3600 seconds (1 hour)
- `backoffFactor`: 2.0 (exponential multiplier)
- `maxDelay`: 86400 seconds (24 hours)
- `jitter`: Uniform random offset between 0 and 300 seconds (5 minutes) to avoid thundering herds.

### Default Policy Values
- **Max Automated Attempts**: 3 attempts.
- **Grace Period**: 7 days from initial failure timestamp.
- **Recovery Deadline**: 14 days from initial failure.
- **Customer Retry Cooldown**: 15 minutes between customer-initiated retries to prevent gateway abuse.

---

## 3. Ambiguity Fail-Closed Invariant

When an `UNKNOWN_PAYMENT_OUTCOME` occurs:
1. The recovery case status transitions immediately to `OUTCOME_PENDING`.
2. Automated retry scheduling is cancelled (`nextRetryAt = null`).
3. An administrative alert is logged.
4. No further charges may be initiated on this case until authoritative reconciliation is performed (`MARK_PAID`, `MARK_DECLINED`, or `RETRY_ALLOWED`).
