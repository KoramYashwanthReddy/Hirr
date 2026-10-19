# Risk Signals & Scoring Engine Specification

## 1. Supported Risk Signals

| Signal Code | Signal Type | Severity | Default Contribution | Description |
|---|---|---|---|---|
| `PAYMENT_ATTEMPT_VELOCITY_HIGH` | VELOCITY | HIGH / CRITICAL | +30 to +45 | >= 5 attempts in 15 mins (+30); >= 10 attempts in 15 mins (+45). |
| `REPEATED_PAYMENT_DECLINES` | DECLINE_HISTORY | HIGH | +35 | >= 3 confirmed failed payment transactions in the past 2 hours. |
| `ORDER_AMOUNT_MISMATCH` | CONSISTENCY | CRITICAL | +55 | Discrepancy between requested amount and authoritative transaction record. |
| `CURRENCY_MISMATCH` | CONSISTENCY | CRITICAL | +50 | Currency code discrepancy between request and authoritative entity. |
| `REFUND_VELOCITY_HIGH` | REFUND | HIGH | +35 | >= 3 refund requests for billing account in 24 hours. |
| `DUPLICATE_REFUND_ATTEMPT` | REFUND | MEDIUM | +30 | Repeated refund attempts against the same transaction identifier. |
| `REFUND_EXCEEDS_PAYMENT` | REFUND | CRITICAL | +65 | Cumulative refunds exceed the original transaction amount. |
| `INVALID_CHECKOUT_REUSE` | CHECKOUT | HIGH | +40 | Attempt to evaluate or initiate payment on an expired or completed session. |
| `IDEMPOTENCY_ABUSE_PATTERN` | INTEGRITY | HIGH | +35 | Idempotency key reused with conflicting payload fingerprints. |
| `UNTRUSTED_TRANSACTION_ASSOCIATION` | SECURITY | CRITICAL | +60 | Transaction belongs to a different billing account than caller account. |
| `SUSPICIOUS_IP_BURST` | NETWORK | MEDIUM | +25 | Rapid burst observed from client IP. |

---

## 2. Deterministic Scoring Model

- **Score Range**: Strictly clamped to `[0, 100]`.
- **Threshold Mapping (Configurable via Policy)**:
  - `0 <= Score < lowThreshold (25)`: `LOW` -> `ALLOW`
  - `lowThreshold (25) <= Score < mediumThreshold (50)`: `MEDIUM` -> `REQUIRE_ADDITIONAL_VERIFICATION`
  - `mediumThreshold (50) <= Score < highThreshold (75)`: `HIGH` -> `MANUAL_REVIEW`
  - `Score >= highThreshold (75)`: `CRITICAL` -> `BLOCK`

---

## 3. Decision Semantics

- **ALLOW**: Permits the operation to continue through standard workflows. Does not bypass cryptographic signature verification.
- **REQUIRE_ADDITIONAL_VERIFICATION**: Flags the transaction for multi-factor or secondary authorization checks.
- **MANUAL_REVIEW**: Automatically generates a durable `RiskCaseEntity` in `OPEN` state.
- **BLOCK**: Halts payment initiation or operation execution with a security exception, preventing downstream gateway calls.
