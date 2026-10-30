# Module 21 — Rescheduling & Cancellation Rules

## 1. Principles of Safe Scheduling Lifecycle Transitions

In recruitment operations, interviews are frequently adjusted due to candidate schedule changes, emergency interviewer conflicts, or hiring priorities.

Uncontrolled rescheduling or cancellation leads to orphaned calendar slots, dropped candidates, and audit compliance failures. Module 21 enforces strict lifecycle invariants:

1. **Atomic Rescheduling with Rollback Safety**: If a proposed reschedule slot conflicts with another interview, violates working hours, or fails validation, the rescheduling transaction aborts immediately and the original confirmed booking remains intact and active.
2. **Terminal State Immutability**: Interviews in terminal states (`COMPLETED`, `CANCELLED`) cannot be scheduled, rescheduled, or cancelled again.
3. **Audit History & Reason Attribution**: Every rescheduling or cancellation event records an immutable `InterviewStatusHistory` entry capturing the actor, timestamp, previous status, new status, and the mandatory business reason.
4. **Slot Release**: When an interview is cancelled, its scheduled time slot is immediately freed from active conflict queries, allowing interviewers to accept other bookings.

---

## 2. State Transition Lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Created (Module 20)
    DRAFT --> SCHEDULED: scheduleInterview()
    SCHEDULED --> RESCHEDULED: rescheduleInterview()
    RESCHEDULED --> RESCHEDULED: rescheduleInterview()
    SCHEDULED --> CANCELLED: cancelInterview()
    RESCHEDULED --> CANCELLED: cancelInterview()
    SCHEDULED --> COMPLETED: Interview Done (Module 23)
    RESCHEDULED --> COMPLETED: Interview Done (Module 23)
    CANCELLED --> [*]: Terminal State
    COMPLETED --> [*]: Terminal State
```

---

## 3. Rescheduling Invariants

### 3.1 Self-Exclusion Rule
When evaluating whether a reschedule request conflicts with existing commitments, the interview being rescheduled (`interviewId`) is passed as `excludeInterviewId` to the conflict engine.
This prevents an interview from detecting a false conflict with its own current schedule.

### 3.2 Time Zone Re-Anchoring
When rescheduling, the request specifies:
- `scheduledAt`: The new local date and time.
- `timezone`: The client's IANA time zone (e.g., `America/New_York`, `Asia/Kolkata`).
- `durationMinutes`: The duration of the session.
- `reason`: The human-readable rationale for the reschedule (e.g., `"Candidate requested morning slot due to exam"`).

The service converts `scheduledAt` to UTC instant, adjusts for any DST transitions, validates against conflicts, and updates both `scheduledAt` and `timezone` on the `Interview` record.

### 3.3 Application Terminal Guard
If the underlying `JobApplication` has transitioned to a terminal state (`REJECTED`, `WITHDRAWN`, `HIRED`), any reschedule attempt throws `InvalidInterviewStatusTransitionException`.

---

## 4. Cancellation Invariants

### 4.1 Required Reason
Every cancellation requires a non-blank reason:
```java
public class CancelInterviewRequest {
    @NotBlank(message = "Cancellation reason is required")
    @Size(max = 1000, message = "Cancellation reason must not exceed 1000 characters")
    private String reason;
}
```

### 4.2 Status History Recording
The cancellation workflow invokes:
```java
interview.setStatus(InterviewStatus.CANCELLED);
interview.setCancellationReason(reason);
Interview saved = interviewRepository.save(interview);
recordStatusHistory(saved, currentStatus, InterviewStatus.CANCELLED, reason, actor);
```

### 4.3 Slot Deactivation
Because `InterviewConflictDetectionService` queries only active statuses (`SCHEDULED`, `RESCHEDULED`), setting status to `CANCELLED` instantly frees the calendar slot for other hiring processes without manual slot deletion.

