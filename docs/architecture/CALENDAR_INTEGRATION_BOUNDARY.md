# CALENDAR INTEGRATION & AVAILABILITY DOMAIN BOUNDARY SPECIFICATION

**Module:** 33 — Calendar Integration, Availability & Interview Scheduling  
**Author:** HirrApp Enterprise Architecture Team  
**Status:** Active Architectural Standard  

---

## 1. Domain Purpose & Context

The **Calendar Domain** manages schedule availability, working hours, busy intervals, slot reservations, and external calendar synchronization (Google Calendar, Microsoft Outlook) for all participants on the HirrApp platform.

It operates in tight coordination with the **Interview Service** (Module 32), which holds single-writer authority over interview business logic and state machine lifecycles (`SCHEDULED`, `COMPLETED`, `CANCELLED`).

```
+-------------------------------------------------------------------+
|                        HIRRAPP GATEWAY                            |
+-------------------------------------------------------------------+
                               |
               +---------------+---------------+
               |                               |
               v                               v
+-----------------------------+ +-----------------------------+
|      INTERVIEW SERVICE      | |       CALENDAR DOMAIN       |
|  - Lifecycle State Machine  | |  - Working Hours (Weekly)   |
|  - Candidate Applications   | |  - Custom Exceptions        |
|  - Interview Scorecards     | |  - Slot Reservations        |
|  - Evaluations & Feedback   | |  - Busy Interval Math       |
|  - Interview Aggregate ID   | |  - Google / Outlook Sync    |
+-----------------------------+ +-----------------------------+
               |                               |
               +--- Domain Events via Kafka ---+
                    (Outbox / Consumer Inbox)
```

---

## 2. Single-Writer Entity Ownership

The Calendar Domain maintains strict single-writer ownership over the following database entities:

| Entity | Primary Key | Description |
|---|---|---|
| `Calendar` | `id (Long)` | Platform calendar record (Personal or Company scope). |
| `CalendarEvent` | `id (Long)` | Platform internal calendar events (meetings, reminders). |
| `CalendarConnection` | `id (Long)` | OAuth connection to external providers (Google / Microsoft). |
| `UserWorkingHours` | `id (Long)` | Weekly recurring working hour definitions per user. |
| `UserAvailabilityException` | `id (Long)` | One-off overrides (holidays, personal leave, custom hours). |
| `AvailabilitySlot` | `id (Long)` | Persistent time slot reservations (`INTERVIEW_RESERVED`). |
| `ExternalCalendarEvent` | `id (Long)` | Mapping between internal events/interviews and provider event IDs. |

### Forbidden Dependencies
- The Calendar Domain **never** modifies `Interview` or `Evaluation` records directly in the database.
- The Interview Service **never** modifies `CalendarConnection`, `AvailabilitySlot`, or `ExternalCalendarEvent` directly in the database.
- Cross-domain interactions occur exclusively through REST APIs, Internal S2S endpoints, or Kafka domain events.

---

## 3. Provider Integration Boundary

### Supported Providers
1. **Google Calendar:**
   - Client: Google Calendar REST API v3.
   - Authentication: OAuth 2.0 with offline refresh tokens.
   - Conference Provider: Google Meet.
2. **Microsoft Outlook / Office 365:**
   - Client: Microsoft Graph API v1.0.
   - Authentication: OAuth 2.0 via Azure AD.
   - Conference Provider: Microsoft Teams.

### Token Security & Zero-Leakage Policy
- All `accessToken` and `refreshToken` fields stored in `calendar_connections` are encrypted using AES-256-GCM via `TokenEncryptionService`.
- No plaintext tokens appear in logs, audit records, or browser responses.
- OAuth redirect URLs and CSRF state parameters are strictly validated prior to token exchange.
