# Export Job Lifecycle — HUSP Module 74

## 1. State Machine

```mermaid
stateDiagram-v2
    [*] --> REQUESTED: User submits export request
    REQUESTED --> PENDING: Initial criteria validated
    PENDING --> RUNNING: Background worker begins batch fetch
    RUNNING --> COMPLETED: All records fetched, document stored
    RUNNING --> COMPLETED_WITH_WARNINGS: Partial results or truncated
    RUNNING --> FAILED: File generation or storage failure
    REQUESTED --> CANCELLED: Cancel requested before completion
    PENDING --> CANCELLED: Cancel requested in queue
    RUNNING --> CANCELLED: Cancelled during execution
    COMPLETED --> EXPIRED: Expiration threshold exceeded (>30 days)
```

## 2. Status Definitions

- **`REQUESTED`**: Initial job submission received and validated. Audit log generated.
- **`PENDING`**: Job queued for background execution worker.
- **`RUNNING`**: Worker is fetching candidate records and compiling file. Incremental progress updated every 50 records.
- **`COMPLETED`**: Document compiled, SHA-256 verified, file stored in private repository, and user notified.
- **`COMPLETED_WITH_WARNINGS`**: Completed with partial results if remote service limit reached.
- **`FAILED`**: Unrecoverable exception during retrieval, compilation, or disk writing.
- **`CANCELLED`**: Cancelled explicitly by user before completion.
- **`EXPIRED`**: Retention window exceeded; physical file purged during automated sweep.

