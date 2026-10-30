# Module 22 — Interview Event Mapping & Synchronization Lifecycle

## 1. Domain Correlation & Entity Mapping

The correlation between canonical HirrApp interview entities (`Interview`) and external third-party calendar events is established via `ExternalCalendarEvent`.

```mermaid
erDiagram
    INTERVIEWS ||--o{ EXTERNAL_CALENDAR_EVENTS : "mapped to"
    USERS ||--o{ EXTERNAL_CALENDAR_EVENTS : "owned by"
    CALENDAR_CONNECTIONS ||--o{ EXTERNAL_CALENDAR_EVENTS : "synchronized via"

    EXTERNAL_CALENDAR_EVENTS {
        bigint id PK
        bigint user_id FK
        bigint interview_id FK
        bigint calendar_connection_id FK
        varchar provider
        varchar external_calendar_id
        varchar external_event_id
        varchar etag
        varchar sync_direction
        varchar sync_status
        timestamp last_synced_at
        timestamp last_sync_attempt_at
        varchar failure_reason
        int retry_count
        timestamp next_retry_at
        bigint version
    }
```

### Key Mapping Rules:
1. **Uniqueness & Determinism**:
   - For a given user and interview, at most one active `ExternalCalendarEvent` mapping exists (`(user_id, interview_id)` index).
   - For an external provider connection and event ID, mapping is indexed on `(calendar_connection_id, external_event_id)`.
2. **Lean Persistence**:
   - The mapping table stores ONLY correlation metadata: `external_event_id`, `etag`, `sync_status`, `retry_count`, and `failure_reason`. Full candidate profiles or interview notes are NEVER duplicated into this table.

---

## 2. Synchronization Lifecycle

```mermaid
flowchart TD
    Init[Interview Scheduled in Module 21] --> Evt[InterviewScheduledEvent AFTER_COMMIT]
    Evt --> CheckConn{User Has Connected Calendar?}
    CheckConn -- No --> NoOp[Status = PENDING, Graceful Exit]
    CheckConn -- Yes --> CheckMap{External Event Mapped?}
    CheckMap -- Yes --> CallUpdate[Provider.updateEvent]
    CheckMap -- No --> CallCreate[Provider.createEvent]
    CallCreate --> ResultCheck{Provider HTTP Result}
    CallUpdate --> ResultCheck
    ResultCheck -- Success (200/201) --> MarkSynced[Set sync_status = SYNCED, last_synced_at = NOW]
    ResultCheck -- Failure / Timeout --> MarkFailed[Set sync_status = FAILED, record failure_reason, schedule exponential backoff]
```

---

## 3. Operations Across Interview Lifecycles

### 3.1 Initial Event Creation (`scheduleInterview`)
1. Translates `Interview` to `CalendarEventPayload` using `buildInterviewPayload(interview)`.
2. Resolves time zone: Uses canonical `interview.getTimezone()` (e.g. `America/New_York`), preventing wall-clock drift.
3. Invokes `providerService.createEvent(accessToken, calendarId, payload)`.
4. Saves external event ID and etag on `ExternalCalendarEvent`, marking status `SYNCED`.

### 3.2 Rescheduling Synchronization (`rescheduleInterview`)
1. When interview time changes, `InterviewRescheduledEvent` is received.
2. Looks up existing `external_event_id` from mapping.
3. Invokes `providerService.updateEvent(accessToken, calendarId, externalEventId, payload)` with new start/end times and timezone.
4. **Idempotency Guarantee**: Updates the exact existing external event. NEVER creates a second or duplicate event on the user's calendar.

### 3.3 Cancellation Synchronization (`cancelInterview`)
1. When interview is cancelled internally, `InterviewCancelledEvent` is received.
2. Invokes `providerService.deleteEvent(accessToken, calendarId, externalEventId)`.
3. Sets `sync_status = CANCELLED`, updating `last_synced_at`.
4. **Non-Destructive Invariant**: The canonical `Interview` in PostgreSQL remains preserved with status `CANCELLED` and `cancellation_reason`. Only the external calendar event is removed or set to cancelled.

---

## 4. Privacy-Safe Event Formatting

Calendar descriptions and invitations may be shared with external participants. Therefore, `buildInterviewPayload` enforces strict redaction:

- **Safe Title**: `Interview: [Job Title] — [Round Name]`
- **Safe Description**:
  ```text
  Interview for Senior Distributed Systems Architect at Acme Corp
  Round: TECHNICAL
  Interview Type: VIDEO
  Location: Virtual Room A
  Meeting Link: https://meet.google.com/abc-xyz

  Managed via HirrApp
  ```
- **Redacted Information**:
  - `interview.getNotes()`: Recruiter private internal notes are strictly omitted.
  - Evaluation rubrics, scorecards, and hiring decision notes are excluded.
  - Candidate sensitive personal details (resumes, home addresses, phone numbers) are never attached.

