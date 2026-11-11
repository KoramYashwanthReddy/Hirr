# Calendar

## Purpose

This capability is implemented in the core backend domain package com.hyrrapp.modules.calendar. It is documented as a repository domain boundary; this page does not imply that the code is already deployed as an independent service.

## Code ownership

- Backend package: src/main/java/com/hyrrapp/modules/calendar/
- Related independent services, when present: services/
- Shared frontend workspaces: frontend/app/ and frontend/js/
- Core configuration and authorization: src/main/java/com/hyrrapp/config/

## Included documentation

- [Textual and visual flow](flow.md)

- [Backend](backend.md)
- [UI](ui.md)
- [Contracts, security, and data](contracts-security-data.md)
- [Improvements and delivery plan](improvements.md)

## Cross-cutting references

- [Backend architecture](../../architecture/backend/README.md)
- [UI architecture](../../architecture/ui/README.md)
- [API and security standards](../../standards/api-and-security.md)
- [Codebase audit](../../audits/codebase-audit.md)

## End-to-end flow

This representative path follows the feature from its UI/API entry through the implementation and data boundary. Other operations may use the additional controllers listed in `backend.md`.

```mermaid
flowchart LR
    Actor[User or triggering process] --> UI[Feature UI or API caller]
    UI --> Client[Feature wrapper / shared HTTP client]
    Client --> Entry[CalendarAdminController]
    Entry --> Guard[Validate request, identity, permission, tenant]
    Guard --> Service[CalendarAdminServiceImpl]
    Service --> Repository[AvailabilitySlotRepository]
    Repository --> Store[(Database / read model)]
    Service -. optional configured hook .-> Hook[Provider, event, webhook, or worker]
    Store --> Result[Response DTO / operation result]
    Hook -. outcome .-> Result
    Result --> Client
    Client --> UI
```

### Handoffs to trace in source

- **Entry point:** `CalendarAdminController` (`src/main/java/com/hyrrapp/modules/calendar/controller/CalendarAdminController.java`).
- **Business rules:** `CalendarAdminServiceImpl` (`src/main/java/com/hyrrapp/modules/calendar/service/impl/CalendarAdminServiceImpl.java`).
- **Data boundary:** `AvailabilitySlotRepository`; representative record: `AvailabilitySlot`.
- **UI paths found:**
  - `frontend/app/user/calendar/calendar.js`
  - `frontend/app/user/calendar/calendar.html`
  - `frontend/app/user/calendar/calendar.css`
  - `frontend/app/admin/calendar/index.html`
  - `frontend/app/company-admin/calendar/index.html`
- **Provider/event hooks found in this package:**
  - `CalendarMeetingServiceImpl.java`
  - `GoogleCalendarProvider.java`
  - `MicrosoftCalendarProvider.java`

A controller response describes persisted state. If a downstream provider is asynchronous, show its durable pending/failed state rather than implying completion.


