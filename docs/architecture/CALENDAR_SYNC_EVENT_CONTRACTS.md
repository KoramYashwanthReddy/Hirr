# CALENDAR SYNCHRONIZATION EVENT CONTRACTS SPECIFICATION

**Module:** 33 — Calendar Integration, Availability & Interview Scheduling  
**Author:** HirrApp Enterprise Architecture Team  
**Status:** Active Architectural Standard  

---

## 1. Kafka Event Infrastructure

All calendar synchronization and availability change events are published through HirrApp's **Transactional Outbox Pattern** to ensure zero message loss even in the event of broker downtime or network partition.

### Topic Registry
- **Topic:** `hyrrapp.calendar.sync.v1`
- **Partitions:** 6
- **Replication Factor:** 3 (Production) / 1 (Dev)
- **Key Strategy:** `aggregateId` (e.g. `INTERVIEW#123` or `USER#456`) to guarantee strict in-order partition processing per entity.

---

## 2. Event Catalog & Descriptors

Registered in `DomainEventCatalog`:

| Event Code | Event Type | Description |
|---|---|---|
| `EVT-CAL-001` | `InterviewCalendarSyncRequested` | Emitted when an interview is scheduled/rescheduled and external calendar sync is queued. |
| `EVT-CAL-002` | `InterviewCalendarSyncCompleted` | Emitted when external provider (Google/Outlook) confirms event creation/update. |
| `EVT-CAL-003` | `InterviewCalendarSyncFailed` | Emitted when external provider sync fails after maximum retries or non-retryable error. |
| `EVT-CAL-004` | `InterviewAvailabilityChanged` | Emitted when an interviewer modifies working hours or adds availability exceptions. |

---

## 3. JSON Schema & Payload Specifications

### 3.1 `InterviewCalendarSyncRequested` (`EVT-CAL-001`)
```json
{
  "eventId": "evt_9c8b7a6d5e4f",
  "eventType": "InterviewCalendarSyncRequested",
  "aggregateType": "INTERVIEW",
  "aggregateId": "1001",
  "timestamp": "2026-10-25T10:00:00Z",
  "traceId": "8a7b6c5d4e3f2a1b",
  "payload": {
    "interviewId": 1001,
    "companyId": 42,
    "candidateUserId": 201,
    "interviewerUserId": 305,
    "provider": "GOOGLE",
    "operation": "CREATE",
    "startTime": "2026-10-28T14:00:00Z",
    "endTime": "2026-10-28T15:00:00Z",
    "timezone": "America/New_York",
    "meetingTitle": "Technical Architecture Interview",
    "meetingLink": "https://meet.google.com/abc-defg-hij"
  }
}
```

### 3.2 `InterviewCalendarSyncCompleted` (`EVT-CAL-002`)
```json
{
  "eventId": "evt_1a2b3c4d5e6f",
  "eventType": "InterviewCalendarSyncCompleted",
  "aggregateType": "INTERVIEW",
  "aggregateId": "1001",
  "timestamp": "2026-10-25T10:00:02Z",
  "traceId": "8a7b6c5d4e3f2a1b",
  "payload": {
    "interviewId": 1001,
    "externalEventId": "google_event_987654321",
    "provider": "GOOGLE",
    "calendarId": "primary",
    "syncedAt": "2026-10-25T10:00:02Z",
    "etag": "etag-interview-1730000000"
  }
}
```

### 3.3 `InterviewCalendarSyncFailed` (`EVT-CAL-003`)
```json
{
  "eventId": "evt_4f5e6d7c8b9a",
  "eventType": "InterviewCalendarSyncFailed",
  "aggregateType": "INTERVIEW",
  "aggregateId": "1001",
  "timestamp": "2026-10-25T10:00:05Z",
  "traceId": "8a7b6c5d4e3f2a1b",
  "payload": {
    "interviewId": 1001,
    "provider": "GOOGLE",
    "errorCode": "503_SERVICE_UNAVAILABLE",
    "errorMessage": "Provider API timed out after 3 retries",
    "retryCount": 3,
    "isFatal": false,
    "nextRetryAt": "2026-10-25T10:40:05Z"
  }
}
```

### 3.4 `InterviewAvailabilityChanged` (`EVT-CAL-004`)
```json
{
  "eventId": "evt_3d2c1b0a9f8e",
  "eventType": "InterviewAvailabilityChanged",
  "aggregateType": "USER",
  "aggregateId": "305",
  "timestamp": "2026-10-25T10:15:00Z",
  "traceId": "1b2c3d4e5f6a7b8c",
  "payload": {
    "userId": 305,
    "companyId": 42,
    "changeType": "WORKING_HOURS_UPDATED",
    "effectiveTimezone": "America/New_York",
    "updatedAt": "2026-10-25T10:15:00Z"
  }
}
```
