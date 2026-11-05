# Module 22: REST API Contracts & Endpoint Specifications

## 1. Overview

Module 22 exposes RESTful endpoints for calendar connections, OAuth authorization flows, manual synchronizations, ICS file export, and unauthenticated provider webhook receivers under `/api/v1/calendar/**`.

---

## 2. Endpoint Index

| Method | Path | Auth / Role | Description |
|:---|:---|:---|:---|
| `GET` | `/api/v1/calendar/connections` | Recruiter, Company Admin | List user's active calendar connections |
| `POST` | `/api/v1/calendar/connections/authorize` | Recruiter, Company Admin | Initiate OAuth flow, generate CSRF state & auth URL |
| `GET` | `/api/v1/calendar/connections/callback` | Public (OAuth redirect) | Exchange authorization code for tokens |
| `DELETE` | `/api/v1/calendar/connections/{connectionId}` | Owner Recruiter | Revoke tokens and disconnect calendar |
| `POST` | `/api/v1/calendar/interviews/{interviewId}/sync` | Interviewer, Recruiter, Admin | Trigger immediate re-synchronization |
| `GET` | `/api/v1/calendar/interviews/{interviewId}/ics` | Authenticated HirrApp User | Download RFC 5545 `.ics` meeting file |
| `POST` | `/api/v1/calendar/webhooks/{provider}` | Unauthenticated (Verified via Token/HMAC) | Ingest provider change notification |

---

## 3. Detailed Request / Response Contracts

### 3.1 List Connections
- **URL**: `GET /api/v1/calendar/connections`
- **Response**: `200 OK`
```json
[
  {
    "id": 101,
    "provider": "GOOGLE",
    "calendarId": "recruiter@example.com",
    "status": "CONNECTED",
    "createdAt": "2026-10-28T10:00:00Z",
    "lastSyncedAt": "2026-10-28T10:15:00Z"
  }
]
```

### 3.2 Initiate OAuth Flow
- **URL**: `POST /api/v1/calendar/connections/authorize`
- **Request Body**:
```json
{
  "provider": "GOOGLE",
  "redirectUri": "https://app.hyrrapp.com/api/v1/calendar/connections/callback"
}
```
- **Response**: `200 OK`
```json
{
  "authorizationUrl": "https://accounts.google.com/o/oauth2/v2/auth?client_id=...&state=a1b2c3d4...",
  "state": "a1b2c3d4..."
}
```

### 3.3 Disconnect Calendar Connection
- **URL**: `DELETE /api/v1/calendar/connections/{connectionId}`
- **Response**: `204 No Content`

### 3.4 Sync Interview to Calendars
- **URL**: `POST /api/v1/calendar/interviews/{interviewId}/sync`
- **Response**: `200 OK`
```json
{
  "interviewId": 45,
  "status": "SYNCED",
  "syncedAt": "2026-10-28T10:20:00Z",
  "externalEvents": [
    {
      "provider": "GOOGLE",
      "externalEventId": "goog-event-789",
      "status": "SYNCED"
    }
  ]
}
```

### 3.5 Download ICS Calendar File
- **URL**: `GET /api/v1/calendar/interviews/{interviewId}/ics`
- **Response**: `200 OK`
- **Content-Type**: `text/calendar; charset=UTF-8`
- **Content-Disposition**: `attachment; filename="interview-45.ics"`
- **Body**:
```
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//HirrApp//Recruitment Platform//EN
METHOD:REQUEST
BEGIN:VEVENT
UID:hirrapp-interview-45@hyrrapp.com
DTSTAMP:20261028T102000Z
DTSTART:20261029T140000Z
DTEND:20261029T150000Z
SUMMARY:Technical Interview: Senior Java Engineer - Alice Smith
DESCRIPTION:Technical interview for Senior Java Engineer at Acme Corp.\n\nMeeting Link: https://meet.google.com/abc-defg-hij
LOCATION:https://meet.google.com/abc-defg-hij
STATUS:CONFIRMED
END:VEVENT
END:VCALENDAR
```

### 3.6 Webhook Change Notification Endpoint
- **URL**: `POST /api/v1/calendar/webhooks/{provider}`
- **Google Headers**:
  - `X-Goog-Channel-Token: <secret-token>`
  - `X-Goog-Resource-State: exists`
  - `X-Goog-Channel-ID: <channel-uuid>`
  - `X-Goog-Message-Number: 1042`
- **Microsoft Validation Handshake**:
  - `POST /api/v1/calendar/webhooks/microsoft?validationToken=token123`
  - Response: `200 OK`, `Content-Type: text/plain`, body: `token123`
- **Response**: `200 OK`
```json
{
  "status": "ACCEPTED",
  "deliveryId": "goog-uuid:1042",
  "receivedAt": "2026-10-28T10:22:00Z"
}
```

