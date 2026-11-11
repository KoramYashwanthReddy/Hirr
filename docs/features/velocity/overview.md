# Velocity

## Purpose

This capability is implemented in the core backend domain package com.hyrrapp.modules.velocity. It is documented as a repository domain boundary; this page does not imply that the code is already deployed as an independent service.

## Code ownership

- Backend package: src/main/java/com/hyrrapp/modules/velocity/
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
    Client --> Entry[ReferralVelocityController]
    Entry --> Guard[Validate request, identity, permission, tenant]
    Guard --> Service[ReferralVelocityServiceImpl]
    Service --> Repository[ReferralVelocityEnforcementRepository]
    Repository --> Store[(Database / read model)]
    Service -. optional configured hook .-> Hook[Provider, event, webhook, or worker]
    Store --> Result[Response DTO / operation result]
    Hook -. outcome .-> Result
    Result --> Client
    Client --> UI
```

### Handoffs to trace in source

- **Entry point:** `ReferralVelocityController` (`src/main/java/com/hyrrapp/modules/velocity/controller/ReferralVelocityController.java`).
- **Business rules:** `ReferralVelocityServiceImpl` (`src/main/java/com/hyrrapp/modules/velocity/service/impl/ReferralVelocityServiceImpl.java`).
- **Data boundary:** `ReferralVelocityEnforcementRepository`; representative record: `ReferralVelocityEnforcement`.
- **UI paths found:**
  - `frontend/app/admin/referral/velocity.js`
  - `frontend/app/admin/referral/velocity.html`
  - `frontend/app/admin/referral/velocity.css`
  - `frontend/app/admin/referral/velocity.api.js`
- **Provider/event hooks found in this package:**
  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

A controller response describes persisted state. If a downstream provider is asynchronous, show its durable pending/failed state rather than implying completion.


