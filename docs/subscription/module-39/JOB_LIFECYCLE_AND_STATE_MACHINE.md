# Job Lifecycle & State Machine

## 1. Lifecycle States

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED: Future Scheduled Execution
    [*] --> PENDING: Immediate Execution
    SCHEDULED --> PENDING: next_attempt_at reached
    PENDING --> RUNNING: Claimed by Worker with Lease
    RUNNING --> SUCCEEDED: Handler Execution Success
    RUNNING --> RETRY_WAIT: Transient Error (attempt < max_attempts)
    RETRY_WAIT --> PENDING: Backoff delay expires
    RUNNING --> DEAD_LETTER: Permanent Error or attempt >= max_attempts
    RUNNING --> PENDING: Lease Expired Recovery
    SCHEDULED --> CANCELLED: Admin Cancellation
    PENDING --> CANCELLED: Admin Cancellation
    RETRY_WAIT --> CANCELLED: Admin Cancellation
    DEAD_LETTER --> PENDING: Manual Admin Retry
    SUCCEEDED --> [*]
    CANCELLED --> [*]
```

### State Definitions
* **`SCHEDULED`**: Future one-time or recurring execution (`scheduled_at > now`).
* **`PENDING`**: Ready for immediate claiming and worker dispatch (`next_attempt_at <= now`).
* **`CLAIMED` / `RUNNING`**: Secured by a worker under a time-bounded lease (`claim_until = now + 60s`) and fenced by `execution_version`.
* **`RETRY_WAIT`**: A transient failure occurred. The job is waiting for its calculated backoff time before returning to `PENDING`.
* **`SUCCEEDED`**: Completed successfully. If recurring, the occurrence is rescheduled for its next period.
* **`FAILED`**: Failure state.
* **`DEAD_LETTER`**: Exhausted maximum retries (default 5) or encountered a non-retryable permanent error.
* **`CANCELLED`**: Cancelled administratively.
