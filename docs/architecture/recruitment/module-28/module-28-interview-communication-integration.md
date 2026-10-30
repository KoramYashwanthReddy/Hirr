# Module 28: Candidate, Recruiter & Interview Communication Management
## Interview Communication Integration

### 1. Integration Scope
Module 28 tightly couples with the interview lifecycle established in Modules 20, 21, and 22. It automatically synchronizes invitations, reschedules, reminders, and cancellations across recruiter and candidate portals.

---

### 2. Event-Driven Lifecycle Triggers
The `RecruitmentCommunicationEventListener` listens to canonical domain events published during interview scheduling operations:

```
┌─────────────────────────────────┐
│     Interview Scheduling Action │
└────────────────┬────────────────┘
                 │
                 ▼
┌─────────────────────────────────┐
│ Spring Event Publication        │
│ (InterviewScheduledEvent,       │
│  InterviewRescheduledEvent,     │
│  InterviewCancelledEvent)       │
└────────────────┬────────────────┘
                 │
                 ▼
┌─────────────────────────────────┐
│ @TransactionalEventListener     │
│ (phase = AFTER_COMMIT)          │
└────────────────┬────────────────┘
                 │
                 ▼
┌─────────────────────────────────┐
│ RecruitmentCommunicationService │
│ handleInterviewEvent(...)       │
└────────────────┬────────────────┘
                 │
                 ▼
┌─────────────────────────────────┐
│ • Resolves candidate & company  │
│ • Renders interview template    │
│ • Checks idempotency key        │
│ • Dispatches in-app & email     │
└─────────────────────────────────┘
```

---

### 3. Interview Variable Resolution
When generating an interview notification, the engine dynamically constructs context variables:
- `candidateName`: Candidate's full name.
- `jobTitle`: Title of the targeted job opening.
- `companyName`: Name of hiring employer.
- `interviewDate`: Formatted date (e.g. `Nov 04, 2026`).
- `interviewTime`: Formatted start time (e.g. `10:00 AM`).
- `meetingLink`: Virtual meeting URL (Google Meet / Teams / Zoom) or location address.
- `round`: Interview round title (e.g. `TECHNICAL`, `MANAGERIAL`).

---

### 4. Idempotency on Lifecycle Events
To prevent duplicate emails when events are replayed or retried by message brokers, the engine calculates a unique idempotency key for each interview event:
- Scheduled: `notif-interview-invitation-{interviewId}`
- Rescheduled: `notif-interview-reschedule-{interviewId}-{timestamp}`
- Cancelled: `notif-interview-cancel-{interviewId}`

If a record with the key exists in `recruitment_communications`, the event handler logs an idempotency replay and safely exits without double-dispatch.

