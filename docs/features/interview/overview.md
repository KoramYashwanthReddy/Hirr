# Interview

## Purpose

This capability is implemented in the core backend domain package com.hyrrapp.modules.interview. It is documented as a repository domain boundary; this page does not imply that the code is already deployed as an independent service.

## Code ownership

- Backend package: src/main/java/com/hyrrapp/modules/interview/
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
    Client --> Entry[InterviewSchedulingController]
    Entry --> Guard[Validate request, identity, permission, tenant]
    Guard --> Service[InterviewSchedulingServiceImpl]
    Service --> Repository[InterviewRepository]
    Repository --> Store[(Database / read model)]
    Service -. optional configured hook .-> Hook[Provider, event, webhook, or worker]
    Store --> Result[Response DTO / operation result]
    Hook -. outcome .-> Result
    Result --> Client
    Client --> UI
```

### Handoffs to trace in source

- **Entry point:** `InterviewSchedulingController` (`src/main/java/com/hyrrapp/modules/interview/controller/InterviewSchedulingController.java`).
- **Business rules:** `InterviewSchedulingServiceImpl` (`src/main/java/com/hyrrapp/modules/interview/service/impl/InterviewSchedulingServiceImpl.java`).
- **Data boundary:** `InterviewRepository`; representative record: `Interview`.
- **UI paths found:**
  - `frontend/app/user/interviews/interviews.js`
  - `frontend/app/user/interviews/interviews.html`
  - `frontend/app/user/interviews/interviews.css`
  - `frontend/app/user/interviews/interviews.api.js`
  - `frontend/app/user/interviews/index.html`
  - `frontend/app/company-admin/interviews/interviews.js`
- **Provider/event hooks found in this package:**
  - `InterviewSchedulingServiceImpl.java`

A controller response describes persisted state. If a downstream provider is asynchronous, show its durable pending/failed state rather than implying completion.


