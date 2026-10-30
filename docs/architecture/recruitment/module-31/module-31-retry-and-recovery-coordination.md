# Module 31: Retry & Recovery Coordination

## 1. Retry Strategies Across Distributed Boundaries
Different distributed boundaries in HirrApp require tailored retry and backoff strategies to prevent cascading failures, thundering herds, and API rate limiting.

---

## 2. Boundary Retry Profiles

### 2.1 Internal Database Retries (Optimistic Locking & Transient Failures)
- **Scope:** Concurrency collisions during status updates or saga state transitions.
- **Strategy:** Immediate retry with jittered backoff (up to 3 attempts).
- **Mechanism:** Spring `@Retryable` or database transaction re-execution upon `OptimisticLockingFailureException`.

### 2.2 External SaaS Calendar Integrations (Google Calendar / Microsoft Graph)
- **Scope:** Third-party API rate limits (HTTP 429), timeouts, or service degradation (HTTP 503).
- **Strategy:** Truncated exponential backoff with full jitter.
  - Initial delay: 2 seconds
  - Multiplier: 2.0
  - Maximum delay: 300 seconds (5 minutes)
  - Max retry attempts: 5
- **Mechanism:** Managed by `RecruitmentDistributedConsistencyService` and the calendar sync runner. Stale sync events older than threshold are picked up by periodic reconciliation sweeps.

### 2.3 Asynchronous Consumer Retries (Module 30 Inbox)
- **Scope:** Processing failures of incoming outbox events.
- **Strategy:** Progressive retry backoff managed by `OutboxConsumerService` (Module 30).
- **Dead-Letter Handling:** After 5 unsuccessful delivery attempts, the event is routed to `dead_letter_events` for manual inspection. Module 31 reconciliation sweeps monitor dead-letter volumes.

---

## 3. Recovery Coordination Architecture

```
                  +------------------------------------+
                  |    Periodic Sweep Coordinator      |
                  |    (@Scheduled or On-Demand)       |
                  +------------------------------------+
                                    |
          +-------------------------+-------------------------+
          |                                                   |
          v                                                   v
+-------------------------------+                   +-------------------------------+
|   Forward-Recovery Engine     |                   |   Authorized Compensation     |
|   (Offers, Hires, Pre-Hire)   |                   |   (Cancelled Interviews)      |
+-------------------------------+                   +-------------------------------+
          |                                                   |
          +-------------------------+-------------------------+
                                    |
                                    v
                  +------------------------------------+
                  |  Recruitment Compensation Guard    |
                  |  (Validates Legal & Domain Policy) |
                  +------------------------------------+
                                    |
                                    v
                  +------------------------------------+
                  |  Recruitment Reconciliation Log    |
                  |  (Auditable Execution Trail)       |
                  +------------------------------------+
```

---

## 4. Idempotency Guarantees
All recovery operations are inherently idempotent:
- **`reconcileOfferAcceptance(offerId)`:** Checks if `PreHireWorkflow` already exists. If present, returns immediately without modifying state.
- **`reconcileFinalHiringConfirmation(confirmationId)`:** Checks if `JobApplication.status == HIRED`. If already `HIRED`, no update is performed.
- **`reconcileInterviewCalendarSync(interviewId)`:** Inspects existing sync events; if already `SYNCED`, leaves untouched; if `PENDING` or `FAILED`, updates metadata safely.

