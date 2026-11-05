# Module 33: Notification Automation Failure Recovery & Reliability Strategy

## 1. Reliability Principles & Failure Classification

The automation engine operates in a distributed, asynchronous environment where external dependencies (messaging brokers, downstream template rendering, database connections) can experience transient or permanent faults. The reliability model classifies failures to prevent poisoning message consumer queues and infinite retry storms:

```mermaid
flowchart TD
    FAIL[Action / Rule Execution Failure] --> CLAS{Failure Classification}
    CLAS -- Transient (DB Lock / Network Timeout) --> RETRY[Retry with Exponential Backoff + Jitter]
    RETRY --> LIMIT{Exceeded Max Retries?}
    LIMIT -- Yes --> FAILED_STATE[Mark Execution as FAILED]
    LIMIT -- No --> RETRY_AGAIN[Reschedule Execution]
    CLAS -- Permanent (Schema Mismatch / Malformed Template) --> DLQ[Dead-Letter / Non-Retryable Failure]
    DLQ --> FAILED_STATE
    FAILED_STATE --> AUDIT[Write Audit & Telemetry Log]
```

### Failure Categories

| Error Classification | Examples | Handling Strategy |
|---|---|---|
| **Transient Fault** | Database connection timeout, lock acquisition contention, temporary downstream service 503. | Retried up to 3 times with exponential backoff ($10\text{s}, 20\text{s}, 40\text{s}$) with jitter. |
| **Permanent / Semantic Fault** | Malformed template missing mandatory variables, invalid recipient format, unsupported action type. | Immediate termination; marked `FAILED` with explicit error summary. No blind re-execution. |
| **Duplicate / Stale Event** | Inbound event replay with existing deduplication key. | Recorded as `SKIPPED` (duplicate); logged at `INFO` level; zero downstream calls. |
| **Condition Mismatch** | Event payload attributes do not satisfy rule criteria. | Recorded as `SKIPPED` (conditions not met); zero downstream calls. |

---

## 2. Partial Failure Handling in Multi-Action Rules

When a rule defines multiple actions (e.g., dispatching an email notification AND scheduling a 24-hour reminder job):
1. **Isolated Action Execution**: Actions are processed iteratively.
2. **Action Result Aggregation**: Each action captures its own execution status and return metadata.
3. **Audit Trail Persistence**: The execution record records the combined result string (e.g. `dispatched-notification; scheduled-job-id=812`).
4. **Exception Containment**: A failure in one secondary action is caught, classified, and logged without silently discarding previously completed actions.

---

## 3. Scheduled Workflow Crash Recovery

If the application instance executing a batch of due scheduled workflows crashes or restarts:
1. **Durable Database State**: Scheduled workflows remain persisted in `notification_automation_executions` with their target UTC scheduled time.
2. **Stale Lease Reclaiming**: Any workflow execution left in `RUNNING` state beyond lease timeout ($> 5$ minutes without heartbeat or completion) is automatically reclaimed and reset to `PENDING` during the subsequent scanner pass.
3. **Idempotent Dispatch**: Re-execution of the workflow will not create duplicate notifications due to downstream idempotency keys generated deterministically.

