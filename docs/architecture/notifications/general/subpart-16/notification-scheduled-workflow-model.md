# Module 33: Notification Scheduled Workflow Model & Timezone Normalization

## 1. Architectural Purpose
The `NotificationScheduledWorkflowManager` provides deterministic, durable, and timezone-safe execution of time-delayed notifications, candidate reminders, recurring summaries, and automated cleanup.

Rather than relying on volatile in-memory timers (`java.util.Timer`, unpersisted `TaskScheduler`), scheduled workflows are durably registered in PostgreSQL with:
- Strict UTC timestamps.
- Explicit tenant scoping (`tenant_id`).
- Reference to target business entities (e.g. `INTERVIEW:102`).
- Safe state-based cancellation semantics.

---

## 2. Timezone Normalization Strategy

All incoming scheduling requests specifying client local time (e.g. `America/New_York`, `Asia/Kolkata`, `Europe/London`) are normalized to UTC prior to database persistence:

```java
// Normalize client time to UTC
ZoneId zoneId;
try {
    zoneId = ZoneId.of(timeZoneString);
} catch (Exception e) {
    zoneId = ZoneId.of("UTC");
}

ZonedDateTime zdt = localScheduledTime.atZone(zoneId);
LocalDateTime utcScheduledTime = zdt.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
```

When evaluating due executions:
$$\text{Current UTC Time} \ge \text{Scheduled Time (UTC)}$$

This completely eliminates daylight saving transitions, local server offset discrepancies, and multi-region deployment clock skew.

---

## 3. Scheduled Workflow Lifecycle & Concurrency Control

```mermaid
stateDiagram-v2
    [*] --> PENDING: Schedule Workflow (UTC Normalized)
    PENDING --> RUNNING: Claim Due Workflow (Atomic Lease)
    RUNNING --> COMPLETED: Dispatch Actions Successfully
    RUNNING --> FAILED: Execution Exception / Exhausted
    PENDING --> CANCELLED: Explicit Cancel / Entity Update
    FAILED --> [*]
    COMPLETED --> [*]
    CANCELLED --> [*]
```

### Claiming and Due Execution Polling

1. **Periodic Due-Workflow Scan**: The workflow manager polls `notification_automation_executions` for records where:
   - `status = 'PENDING'`
   - `scheduled_time <= :now` (evaluated at `ZoneOffset.UTC`)
2. **Atomic State Transition**: The record status transitions from `PENDING` to `RUNNING` within an isolated transaction boundary, preventing double execution across horizontal replicas.
3. **Action Dispatch**: The engine executes the bound rule actions (e.g. sending pre-interview reminder notifications).
4. **Completion**: Updates record status to `COMPLETED` and sets `completed_at = now()`.

---

## 4. Workflow Cancellation & Target Invalidation

When business conditions change—such as an interview being cancelled or a candidate withdrawing an application—pending workflows associated with that entity must be cancelled immediately.

### Cancellation Semantics
- `cancelPendingWorkflows(Long tenantId, String entityType, String entityId)`:
  - Finds all executions matching `tenant_id`, `target_entity_type`, `target_entity_id`, and `status = 'PENDING'`.
  - Atomically marks them as `CANCELLED` with a timestamp and audit reason.
  - Prevents late execution of stale reminders.

