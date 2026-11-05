# KAFKA RETRY & DEAD-LETTER POLICY

## Module 20: Operational Failure Topics & Consumer Recovery

---

## 1. Three-Tier Failure Isolation

```
[Primary Topic: hyrrapp.application.pipeline.v1]
        |
        +---- Transient Consumer Error ----> [Retry Topic: ...v1.retry (backoff)]
        |                                             |
        |                                             +---- Success ----> Done
        |                                             |
        +---- Permanent Error / Exhausted Max Retries +-----------------> [DLQ Topic: ...v1.dlq]
```

---

## 2. Paired Failure Topics

For every primary domain topic `hyrrapp.<domain>.<purpose>.v<ver>`, the platform provisions:
1. **Retry Topic (`.retry`):** Backoff delay queue for transient consumer processing failures.
2. **Dead-Letter Topic (`.dlq`):** Quarantine queue for unprocessable messages or permanent schema failures.

Both topics preserve original `eventId`, message keys, headers, and CloudEvents envelopes.\n