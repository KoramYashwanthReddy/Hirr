# Module 36 — Retry Policies & Failure Classification

## 1. Overview

Not all message processing failures are equal. Blindly retrying every failed event causes cascading service outages, log pollution, and thread exhaustion when the underlying root cause is non-recoverable. Module 36 establishes a rigorous taxonomy of failure categories and deterministic retry strategies.

---

## 2. Failure Classification Taxonomy

| Category | Description | Retry Strategy | Dead-Letter Destination |
| :--- | :--- | :--- | :--- |
| `TRANSIENT` | Temporary network timeouts, database lock timeouts, connection resets. | Exponential backoff with jitter up to max retry attempts (default: 5). | Moved to DLQ with `FailureCategory.TRANSIENT` only after retry exhaustion. |
| `PERMANENT_SCHEMA_VIOLATION` | Message payload fails JSON schema validation or misses required fields. | **Zero retries**. Immediate dead-letter isolation. | Moved to DLQ with `FailureCategory.PERMANENT_SCHEMA_VIOLATION`. |
| `PERMANENT_PAYLOAD_CORRUPT` | Byte truncation, illegal character encoding, invalid JSON structure. | **Zero retries**. Immediate dead-letter isolation. | Moved to DLQ with `FailureCategory.PERMANENT_PAYLOAD_CORRUPT`. |
| `BUSINESS_RULE_VIOLATION` | Business precondition violated (e.g., job already filled, candidate already hired). | **Zero retries**. Logged and isolated. | Moved to DLQ with `FailureCategory.BUSINESS_RULE_VIOLATION`. |
| `DEPENDENCY_OUTAGE` | External downstream 3rd party API returning 500, 502, 503, 504. | Progressive backoff; triggers consumer backpressure pause if persistent. | Moved to DLQ if dependency remains unavailable past backoff envelope. |
| `SECURITY_VIOLATION` | Tenant mismatch, unauthorized causation header, or invalid cryptographic signature. | **Zero retries**. Triggers immediate security audit log. | Quarantined in DLQ with `FailureCategory.SECURITY_VIOLATION`. |

---

## 3. Backoff Formula

For retryable errors:
$$T_{backoff} = \min(T_{max}, T_{initial} \times 2^{attempt}) \pm \Delta_{jitter}$$

- $T_{initial} = 2\text{ seconds}$
- $T_{max} = 300\text{ seconds}$
- $MaxAttempts = 5$
- $\Delta_{jitter} = \text{Random Uniform}(0, 0.2 \times T_{backoff})$

This prevents the "thundering herd" problem when a downstream dependency recovers.

