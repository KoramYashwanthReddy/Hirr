# Module 36 — Safe Message Replay & Idempotency

## 1. Overview

Replaying dead-letter messages in enterprise systems carries high risk. Naive re-delivery can trigger duplicate credit card charges, spam candidates with repeated rejection/interview emails, or corrupt ledger balances. Module 36 enforces a zero-blind-replay policy through deterministic safeguards.

---

## 2. Replay Safeguards

### 1. Mandatory Justification & Super Admin Authorization
Replay cannot be triggered anonymously or without a reason. The operator must specify a non-blank operational justification (e.g., "Downstream payment webhook bug fixed in deployment v2.14"). The caller's authenticated email is recorded in `last_replayed_by` and in the immutable `super_admin_audit_logs`.

### 2. Side-Effect Detection Engine
Before replaying, the system inspects the `eventType` and `payload`:
- **Financial Risk**: Events containing `PAYMENT`, `BILLING`, `SUBSCRIPTION`, `INVOICE` are flagged with a prominent warning: `FINANCIAL: Potential duplicate credit card charge, invoice, or balance mutation`.
- **Communication Risk**: Events containing `NOTIFICATION`, `EMAIL`, `SMS`, `WEBHOOK`, `SLACK` are flagged: `COMMUNICATION: Potential duplicate customer notification or email/SMS blast`.
- **Irreversible Risk**: Events mutating accounts or destructive deletions (`USER_DELETED`, `COMPANY_DELETED`).

### 3. Dry-Run Preview Mode
Operators can execute a dry-run replay (`/preview-replay`). The engine evaluates eligibility, simulates re-enqueue steps, flags side-effect risks, and validates schema without mutating database tables or dispatching events to workers.

### 4. Controlled Batch Replay
Batch replays enforce an upper bound of 50 items per execution (configurable up to a hard cap of 100). This prevents sudden worker saturations, cascading queue backlogs, and rate-limit violations on downstream partner APIs.

