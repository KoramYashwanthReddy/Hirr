# CALENDAR API AND EVENT CONTRACTS

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. REST API Endpoints

### A. Availability & Slots API (`/api/v1/availability`)

| Method | Path | Auth / Roles | Description |
|:---|:---|:---|:---|
| `GET` | `/api/v1/availability/slots` | `USER` | Get authenticated user's availability slots within date range |
| `GET` | `/api/v1/availability/slots/{userId}` | `RECRUITER`, `ADMIN` | Get availability slots for specific user (interviewer) |
| `POST` | `/api/v1/availability/slots` | `USER` | Create a new availability slot for authenticated user |
| `POST` | `/api/v1/availability/slots/{userId}` | `RECRUITER`, `ADMIN` | Create an availability slot for a specific user |
| `DELETE`| `/api/v1/availability/slots/{slotId}` | `USER` (Owner), `ADMIN` | Delete an availability slot |
| `GET` | `/api/v1/availability/working-hours` | `USER` | Get authenticated user's working hours schedule |
| `PUT` | `/api/v1/availability/working-hours` | `USER` | Update working hours (supports `isOvernight = true`) |

### B. Calendar Connections API (`/api/v1/calendar`)

| Method | Path | Auth / Roles | Description |
|:---|:---|:---|:---|
| `GET` | `/api/v1/calendar/connections` | `USER` | List all connected calendars for authenticated user |
| `GET` | `/api/v1/calendar/connect/{provider}` | `USER` | Initiate OAuth flow (returns authorization URL with CSRF state) |
| `GET` | `/api/v1/calendar/callback/{provider}` | Public / Session | Process OAuth callback, exchange code, store encrypted tokens |
| `DELETE`| `/api/v1/calendar/connections/{id}` | `USER` (Owner) | Disconnect calendar and revoke OAuth tokens |
| `POST` | `/api/v1/calendar/connections/{id}/sync` | `USER` (Owner) | Trigger on-demand calendar sync |

---

## 2. Event Contracts (Kafka)

### A. `calendar.connection.created.v1`
```json
{
  "eventId": "uuid-v4",
  "eventType": "calendar.connection.created.v1",
  "aggregateId": "1001",
  "occurredAt": "2026-10-25T00:30:00Z",
  "payload": {
    "connectionId": 1001,
    "userId": 501,
    "provider": "GOOGLE",
    "status": "CONNECTED",
    "grantedScopes": ["https://www.googleapis.com/auth/calendar.events"]
  }
}
```

### B. `calendar.availability.updated.v1`
```json
{
  "eventId": "uuid-v4",
  "eventType": "calendar.availability.updated.v1",
  "aggregateId": "501",
  "occurredAt": "2026-10-25T00:30:00Z",
  "payload": {
    "userId": 501,
    "changeType": "SLOTS_MODIFIED",
    "affectedDateStart": "2026-10-25",
    "affectedDateEnd": "2026-10-31"
  }
}
```\n