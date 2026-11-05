# Module 22 — Calendar Integration & Synchronization

## 1. Executive Summary & Purpose

Module 22 implements the external calendar integration, synchronization, and webhook reliability layer for HirrApp.

In enterprise recruitment workflows, coordinating interviews across recruiters, hiring managers, panel interviewers, and candidates demands seamless interoperability with corporate calendars (e.g., Google Calendar, Microsoft Outlook Calendar). However, external third-party services are subject to transient network failures, provider rate limits, authentication expiries, and webhook delivery anomalies.

Module 22 solves this by establishing a decoupled, reliable, and fault-tolerant architecture that:
1. **Preserves Internal Scheduling Invariants**: The internal interview scheduling system (Modules 20 & 21) remains the authoritative canonical source of truth. Internal bookings NEVER roll back, fail, or block because an external calendar provider is slow, unreachable, or throwing errors.
2. **Asynchronous Decoupled Event Boundary**: Scheduling lifecycle events (`InterviewScheduledEvent`, `InterviewRescheduledEvent`, `InterviewCancelledEvent`) execute through Spring `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, ensuring database commits complete before any external network calls are made.
3. **Idempotent Synchronization**: Translates internal interview events into external calendar events without creating duplicate bookings or phantom calendar slots.
4. **Secure Webhook Ingestion**: Ingests calendar change webhooks with authenticity verification, payload size bounds, replay/duplicate protection via a persistent delivery ledger, and echo suppression to eliminate infinite update loops.
5. **Timezone & Privacy Correctness**: Preserves precise IANA timezones and UTC instants while strictly withholding confidential recruiter notes, candidate evaluation rubrics, and sensitive PII from external calendar invitations.

---

## 2. High-Level Architecture & Workflow

```mermaid
sequenceDiagram
    participant Recruiter as Recruiter / ATS
    participant SchedService as Module 21 Scheduling Engine
    participant DB as PostgreSQL Database
    participant EventBus as Spring Event Publisher
    participant Listener as Module 22 Event Listener
    participant Provider as External Calendar Provider (Google/MS)

    Recruiter->>SchedService: Schedule / Reschedule / Cancel
    SchedService->>DB: Revalidate conflicts & save canonical interview
    SchedService->>EventBus: Publish InterviewScheduledEvent
    SchedService-->>Recruiter: HTTP 200 OK (Confirmed)
    Note over SchedService,DB: Internal transaction committed successfully

    EventBus->>Listener: AFTER_COMMIT callback
    Listener->>Provider: Outbound sync (create/update/delete event)
    alt Provider Success
        Provider-->>Listener: 200 OK (external_event_id, etag)
        Listener->>DB: Update mapping status = SYNCED
    else Provider Failure / Timeout
        Provider-->>Listener: 503 / Timeout / Error
        Listener->>DB: Update mapping status = FAILED, schedule backoff retry
        Note over Listener,DB: Internal schedule remains 100% intact!
    end
```

---

## 3. Core System Components

| Component | Responsibility |
| :--- | :--- |
| **`GoogleCalendarProvider` & `MicrosoftCalendarProvider`** | Provider adapters implementing `CalendarProviderService` for OAuth authorization, token refresh, and event CRUD. |
| **`CalendarIntegrationServiceImpl`** | Core integration service orchestrating outbound synchronization, mapping lookups, .ics generation, and reconciliation. |
| **`InterviewCalendarEventListener`** | `@TransactionalEventListener(phase = AFTER_COMMIT)` listener isolating internal transactions from external network calls. |
| **`CalendarWebhookSecurityService`** | Cryptographic verification, delivery deduplication, replay defense, and webhook loop/echo detection. |
| **`CalendarWebhookController`** | Publicly accessible webhook receiver handling provider handshakes, validation, and idempotent delivery. |
| **`calendar_webhook_deliveries`** | Durable database ledger tracking processed webhook delivery IDs. |
| **`calendar-sync.api.js`** | Pure vanilla JavaScript client adapter for recruiter workspaces. |

---

## 4. Operational Readiness & Provider Matrix

| Provider | Adapter Implementation | Externalized Configuration | Sandbox / Mock Fallback | Real Connectivity Prerequisites |
| :--- | :--- | :--- | :--- | :--- |
| **Google Calendar** | Fully Implemented (`GoogleCalendarProvider`) | Supported via `hyrrapp.calendar.google` | Operational | Requires `GOOGLE_CLIENT_ID` & `GOOGLE_CLIENT_SECRET` in Google Cloud Console with Calendar API enabled. |
| **Microsoft Calendar** | Fully Implemented (`MicrosoftCalendarProvider`) | Supported via `hyrrapp.calendar.microsoft` | Operational | Requires `MICROSOFT_CLIENT_ID` & `MICROSOFT_CLIENT_SECRET` in Azure Portal with Microsoft Graph Calendar scopes. |
| **iCalendar (.ics)** | Fully Implemented (`IcsGenerationService`) | Native RFC 5545 | 100% Operational | Zero external credentials needed; universal compatibility across Apple, Google, and Outlook. |

