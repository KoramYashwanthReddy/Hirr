# Identity

## Purpose

This capability is implemented in the core backend domain package com.hyrrapp.modules.identity. It is documented as a repository domain boundary; this page does not imply that the code is already deployed as an independent service.

## Code ownership

- Backend package: src/main/java/com/hyrrapp/modules/identity/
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
    Client --> Entry[IdentityController]
    Entry --> Guard[Validate request, identity, permission, tenant]
    Guard --> Service[IdentityServiceImpl]
    Service --> Repository[IdentityLoginStateRepository]
    Repository --> Store[(Database / read model)]
    Service -. optional configured hook .-> Hook[Provider, event, webhook, or worker]
    Store --> Result[Response DTO / operation result]
    Hook -. outcome .-> Result
    Result --> Client
    Client --> UI
```

### Handoffs to trace in source

- **Entry point:** `IdentityController` (`src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java`).
- **Business rules:** `IdentityServiceImpl` (`src/main/java/com/hyrrapp/modules/identity/service/impl/IdentityServiceImpl.java`).
- **Data boundary:** `IdentityLoginStateRepository`; representative record: `IdentityLoginState`.
- **UI paths found:**
  - `frontend/app/user/identity/style.css`
  - `frontend/app/user/identity/script.js`
  - `frontend/app/user/identity/index.html`
  - `frontend/app/admin/referral/identity.js`
  - `frontend/app/admin/referral/identity.html`
- **Provider/event hooks found in this package:**
  - `IdentityServiceImpl.java`

A controller response describes persisted state. If a downstream provider is asynchronous, show its durable pending/failed state rather than implying completion.


