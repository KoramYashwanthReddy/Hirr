# Module 22: Reconciliation & Failure Recovery

## 1. Executive Summary

Distributed calendar integration guarantees eventual consistency between internal recruitment schedules and third-party calendar engines. Due to potential network splits, provider downtime, or missed webhook events, a multi-tiered reconciliation and failure-recovery architecture is required to detect and self-heal drifting states without corrupting core recruitment data.

Module 22 implements transactional failure isolation, reconciliation scanners, manual re-sync endpoints, and ICS export fallbacks.

---

## 2. Failure Isolation via Transactional Decoupling

The most critical architectural requirement of Module 22 is that **internal interview scheduling, rescheduling, and cancellation must NEVER fail or roll back due to external provider outages**.

### Architecture:
```
[Recruiter Schedule Action]
           │
           ▼
[InterviewSchedulingServiceImpl]
     │ (Within DB Transaction)
     ├─ Saves Interview entity to PostgreSQL
     ├─ Assigns interviewers, reserves rooms
     └─ Publishes InterviewScheduledEvent
           │
  (Transaction Commits)
           │
           ▼
[InterviewCalendarEventListener]
     │ (@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT))
     └─ Calls CalendarIntegrationService.syncInterviewToCalendars(interviewId)
           │
        (Try / Catch Block)
           ├─ Success -> ExternalCalendarEvent state = SYNCED
           └─ Exception Caught -> Logged at ERROR, ExternalCalendarEvent state = PENDING_RETRY
```

Even if Google or Microsoft is completely unreachable (HTTP 503, connection timed out, DNS failure), the internal interview record is safely committed and visible in HirrApp ATS pipelines.

---

## 3. Reconciliation Capabilities

### 3.1 Scheduled Periodic Reconciliation Sweeper
- Scans `external_calendar_events` where `status = 'PENDING_RETRY'` and `next_retry_at <= NOW()`.
- Executes bounded batch sync (e.g., 50 events per batch) to prevent provider throttling.
- If an event exceeds maximum retry attempts ($5$), its state transitions to `FAILED` and an administrative alert is flagged.

### 3.2 Manual Re-sync Endpoint
- Recruiter or Interviewer can trigger an on-demand re-sync for any interview:
  - `POST /api/v1/calendar/interviews/{interviewId}/sync`
  - Re-fetches the latest state from the internal interview record, verifies tenant authorization, and re-invokes provider adapters.

### 3.3 Provider Webhook Reconciliation
- Inbound change notifications that pass verification trigger an incremental delta fetch from the provider.
- Compares provider event `start_time`, `end_time`, and attendee response statuses (`accepted`, `declined`, `tentative`) against internal interview records.
- Flags scheduling discrepancies (e.g. interviewer declined on calendar) for recruiter attention.

---

## 4. Offline & Fallback: RFC 5545 .ics Export

When recruiters choose not to connect an OAuth 2.0 account, or when corporate policies restrict third-party cloud integrations, HirrApp provides full offline RFC 5545 `.ics` export:
- Endpoint: `GET /api/v1/calendar/interviews/{interviewId}/ics`
- Generates standards-compliant MIME type `text/calendar; charset=UTF-8; method=REQUEST`.
- Preserves UTC start/end stamps, unique `UID`, summary, meeting link, and redacted descriptions.
- Can be imported into Apple Calendar, Thunderbird, or offline Outlook clients.

