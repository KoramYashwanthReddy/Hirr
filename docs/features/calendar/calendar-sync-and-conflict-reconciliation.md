# Calendar Module 21: Calendar Synchronization & Conflict Reconciliation

## Overview & Architecture

Module 21 provides enterprise-grade, bidirectional calendar synchronization and safe conflict reconciliation between HirrApp's recruitment calendar and supported external calendar providers (Google Calendar and Microsoft 365 Outlook/Graph).

---

## 1. Source of Truth & Ownership Policy

| Event Category | Authoritative System | Modifiable Fields in HirrApp | Modifiable Externally | Reconciliation Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **Recruitment Interview** | **HirrApp (Internal)** | All recruitment metadata, time, candidates, scorecards, status | Time, subject, attendees (external changes treated as proposed) | External time shifts or deletions raise an unresolved `TIME_MODIFIED` or `EVENT_DELETED_EXTERNALLY` conflict. Internal interview details are never silently overwritten or purged. |
| **HirrApp Internal Event** | **HirrApp** | Title, description, time, timezone, recurrence | Synced outward to external calendar | Outbound push creates or updates external event. External changes trigger conflict review. |
| **External Imported Event** | **External Provider** | Display only / Free-busy determination | Title, time, description in Google/Outlook | External changes update internal shadow event for availability calculations. |
| **Recurring Series & Occurrences** | **HirrApp / Provider Mapping** | Recurrence rules, series edits, single exception edits | Standard provider occurrence overrides | Series mapped via `externalSeriesId`; occurrence exceptions tracked via `externalOccurrenceId`. |

---

## 2. Conflict Detection & Resolution Matrix

### Conflict Types
- `TIME_MODIFIED`: Event start or end time differs between internal and external calendar.
- `EVENT_DELETED_EXTERNALLY`: Event was deleted in external calendar, but remains scheduled in HirrApp.
- `CONTENT_MODIFIED`: Title, location, or description differs significantly.
- `STALE_UPDATE`: Incoming provider change has an older version or ETag than currently stored.
- `RECURRENCE_MISMATCH`: Recurrence series rule discrepancy between internal rule and provider pattern.

### Resolution Strategies
1. `KEEP_HIRRAPP`: HirrApp internal state is authoritative. Internal state is pushed back to external provider, overwriting external changes.
2. `APPLY_EXTERNAL`: External changes are applied to the internal event (e.g., reschedule accepted by recruiter).
3. `DISCARD_EXTERNAL`: External update is ignored and marked discarded without updating HirrApp event.

---

## 3. Database Schema

### Table: `calendar_sync_conflicts`
Stores detected discrepancies for audit, review, and resolution:
- `id` (BIGSERIAL PRIMARY KEY)
- `user_id` (BIGINT NOT NULL REFERENCES users(id))
- `internal_event_id` (BIGINT REFERENCES calendar_events(id) ON DELETE CASCADE)
- `provider` (VARCHAR(32) NOT NULL)
- `external_event_id` (VARCHAR(255))
- `conflict_type` (VARCHAR(64) NOT NULL)
- `conflicting_fields` (VARCHAR(255))
- `local_snapshot` (TEXT)
- `external_snapshot` (TEXT)
- `resolution_status` (VARCHAR(32) NOT NULL DEFAULT 'UNRESOLVED')
- `resolution_strategy` (VARCHAR(32))
- `resolved_by_user_id` (BIGINT REFERENCES users(id))
- `resolved_at` (TIMESTAMP WITH TIME ZONE)
- `resolution_notes` (TEXT)
- `detected_at` (TIMESTAMP WITH TIME ZONE NOT NULL)
- `created_at` / `updated_at` (TIMESTAMP WITH TIME ZONE NOT NULL)

### Extensions on `external_calendar_events`:
- `external_series_id` (VARCHAR(255))
- `external_occurrence_id` (VARCHAR(255))
- `last_external_modified_at` (TIMESTAMP WITH TIME ZONE)
- `retry_count` (INTEGER DEFAULT 0)
- `next_retry_at` (TIMESTAMP WITH TIME ZONE)
- `version` (BIGINT DEFAULT 0)

---

## 4. Retries & Exponential Backoff

For transient provider errors (HTTP 429, 502, 503, 504, SocketTimeout):
- Backoff calculation: $\text{delaySeconds} = 60 \times 2^{\text{retryCount}} + \text{jitter}$ (max 3600 seconds).
- `retry_count` is incremented, `last_sync_error` recorded, and `next_retry_at` scheduled.
- Maximum retries: 5 attempts before permanent failure flag.
- Background scheduler `CalendarSyncReconciliationScheduler` automatically runs every 15 minutes to retry eligible failed syncs.
- Manual trigger API: `POST /api/v1/calendar/sync/retry-failed`.

---

## 5. Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/calendar/conflicts` | List sync conflicts (with status filter, pagination) |
| `GET` | `/api/v1/calendar/conflicts/summary` | Get aggregated conflict summary counts |
| `GET` | `/api/v1/calendar/conflicts/{id}` | Get specific conflict details |
| `POST` | `/api/v1/calendar/conflicts/{id}/resolve` | Resolve conflict with `KEEP_HIRRAPP`, `APPLY_EXTERNAL`, or `DISCARD_EXTERNAL` |
| `POST` | `/api/v1/calendar/sync/retry-failed` | Manually trigger retry of eligible failed synchronization tasks |
| `POST` | `/api/v1/calendar/webhooks/{provider}` | Webhook listener for Google sync notifications and Microsoft Graph subscriptions |
