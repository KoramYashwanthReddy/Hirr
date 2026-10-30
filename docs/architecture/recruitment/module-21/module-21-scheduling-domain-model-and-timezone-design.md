# Module 21 — Scheduling Domain Model & Timezone Design

## 1. Domain Model Architecture
The scheduling subsystem builds upon the canonical models from Module 20 and the calendar infrastructure from Module 09.

### 1.1 Extended Canonical Interview Entity
```sql
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS timezone VARCHAR(50) DEFAULT 'UTC';
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(1000);
```
- `scheduled_at` (`TIMESTAMP WITHOUT TIME ZONE`): Persisted as canonical UTC instant.
- `duration_minutes` (`INTEGER`): Duration in minutes (15 to 480).
- `timezone` (`VARCHAR(50)`): The original client/target IANA time zone identifier (e.g. `America/New_York`, `Asia/Kolkata`, `Europe/London`).
- `cancellation_reason` (`VARCHAR(1000)`): Documented reason for interview cancellation.
- `version` (`BIGINT`): Concurrency token managing optimistic locking under concurrent updates.

### 1.2 Status Tracking & Invariant History
```sql
ALTER TABLE interview_status_history ADD COLUMN IF NOT EXISTS reason VARCHAR(1000);
```
Every status change (`SCHEDULED`, `RESCHEDULED`, `CANCELLED`, `COMPLETED`, `NO_SHOW`) records:
- `previous_status`
- `new_status`
- `changed_at`
- `changed_by_user_id`
- `reason`

---

## 2. Time-Zone & Date-Time Correctness

### 2.1 Canonical Representation
All interview start times are persisted in canonical UTC date-time representations in the database. When client applications submit scheduling requests, they provide a local date-time and an IANA time zone identifier.

### 2.2 Conversion Flow
```
[Client Local Time + Client Timezone] 
                 |
                 v
   InterviewTimezoneService.toUtcInstant()
                 |
                 v
      [Canonical UTC LocalDateTime]
                 |
                 +-----> Saved to database `interviews.scheduled_at`
                 |
                 v
   InterviewTimezoneService.fromUtcToLocal()
                 |
                 +-----> Recruiter local view (e.g. Asia/Kolkata)
                 +-----> Interviewer local view (e.g. America/New_York)
                 +-----> Candidate local view (e.g. Europe/London)
```

### 2.3 Daylight Saving Time (DST) Invariant Handling
- **Non-Existent Local Time (Spring Forward Gap)**:
  When clocks move forward (e.g., in US Eastern time jumping from 02:00 to 03:00 on the second Sunday in March), a local time like 02:30 AM does not physically exist.
  *Policy*: `InterviewTimezoneService` uses `ZoneRules.getTransition(localDateTime)` and safely shifts the requested instant forward to `transition.getDateTimeAfter()` (03:00 AM EDT), logging a system warning.
- **Ambiguous Local Time (Autumn Fall Back Overlap)**:
  When clocks move backward (e.g. jumping from 02:00 back to 01:00 on the first Sunday in November), local times like 01:30 AM occur twice.
  *Policy*: `InterviewTimezoneService` selects the earlier offset (daylight savings offset) predictably via `ZonedDateTime.ofStrict()`.
- **Invalid Timezone Handling**:
  Unrecognized strings or blank time zones are immediately rejected with `BadRequestException("Invalid or unsupported IANA time zone identifier")`.

