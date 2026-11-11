# Integration

## Purpose

This capability is implemented in the core backend domain package com.hyrrapp.modules.integration. It is documented as a repository domain boundary; this page does not imply that the code is already deployed as an independent service.

## Code ownership

- Backend package: src/main/java/com/hyrrapp/modules/integration/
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
    Client --> Entry[IntegrationOAuthController]
    Entry --> Guard[Validate request, identity, permission, tenant]
    Guard --> Service[IntegrationOAuthServiceImpl]
    Service --> Repository[IntegrationOAuthTransactionRepository]
    Repository --> Store[(Database / read model)]
    Service -. optional configured hook .-> Hook[Provider, event, webhook, or worker]
    Store --> Result[Response DTO / operation result]
    Hook -. outcome .-> Result
    Result --> Client
    Client --> UI
```

### Handoffs to trace in source

- **Entry point:** `IntegrationOAuthController` (`src/main/java/com/hyrrapp/modules/integration/oauth/controller/IntegrationOAuthController.java`).
- **Business rules:** `IntegrationOAuthServiceImpl` (`src/main/java/com/hyrrapp/modules/integration/oauth/service/impl/IntegrationOAuthServiceImpl.java`).
- **Data boundary:** `IntegrationOAuthTransactionRepository`; representative record: `IntegrationOAuthTransaction`.
- **UI paths found:**
  - `frontend/app/integrations/index.html`
  - `frontend/app/integrations/ui/integration-design-system.css`
  - `frontend/app/integrations/ui/integration-components.js`
  - `frontend/app/integrations/script.js`
  - `frontend/app/integrations/readiness/style.css`
  - `frontend/app/integrations/readiness/script.js`
- **Provider/event hooks found in this package:**
  - `IntegrationReadinessServiceImpl.java`
  - `SmtpRelayAdapter.java`

A controller response describes persisted state. If a downstream provider is asynchronous, show its durable pending/failed state rather than implying completion.

## Provider lifecycle from setup to recovery

```mermaid
sequenceDiagram
    actor Admin as Company administrator
    participant UI as Integrations workspace
    participant Core as IntegrationCoreController
    participant OAuth as IntegrationOAuthController / IntegrationOAuthServiceImpl
    participant Provider as External provider
    participant Vault as IntegrationCredentialVaultServiceImpl
    participant Sync as SynchronizationServiceImpl / worker
    participant Import as ImportItemRepository
    participant Webhook as Inbound webhook verification
    participant Domain as Owning business domain

    Admin->>UI: Select provider and configure instance
    UI->>Core: Create instance and validate configuration
    Core->>Core: Check tenant ownership and provider capabilities
    Admin->>UI: Connect provider account
    UI->>OAuth: Initiate authorization
    OAuth->>OAuth: Create expiring state and PKCE challenge when supported
    OAuth-->>UI: Provider authorization URL
    UI->>Provider: Redirect user for consent
    Provider-->>UI: Return authorization code and state
    UI->>OAuth: Submit callback
    OAuth->>OAuth: Validate state, tenant, provider, and expiry
    OAuth->>Provider: Exchange code using server-side client credentials
    Provider-->>OAuth: Access token, refresh token, and scopes
    OAuth->>Vault: Encrypt and store credentials
    OAuth-->>UI: Safe connected status; tokens stay server-side
    Admin->>UI: Start a supported synchronization
    UI->>Sync: Create run for the authorized instance
    Sync->>Sync: Deduplicate active run and queue work after commit
    Sync->>Provider: Fetch supported provider records through adapter
    Provider-->>Sync: Paged external records
    Sync->>Import: Validate, map, and record import/conflict outcomes
    Import-->>UI: Run and item status
    Provider->>Webhook: Send signed event
    Webhook->>Webhook: Verify signature, timestamp, and duplicate event ID
    Webhook->>Domain: Apply an accepted event through the owning domain
    Admin->>UI: Review health, logs, alerts, or disconnect
    UI->>OAuth: Refresh, reauthorize, or disconnect when supported
```

## Lifecycle stages

1. **Configure:** an administrator selects a provider and creates an integration instance. Backend authorization binds it to the allowed company/user scope.
2. **Connect:** `IntegrationOAuthServiceImpl` checks provider configuration, creates an expiring transaction, and uses PKCE for providers that support it. The callback validates transaction state before token exchange.
3. **Protect credentials:** token exchange happens server-side. `IntegrationCredentialVaultServiceImpl` stores credentials encrypted; browser responses contain safe metadata only.
4. **Grant consent:** permissions/scopes are recorded and can be reviewed or revoked. Requests outside the granted scope are denied.
5. **Synchronize:** `SynchronizationServiceImpl` checks the instance and operation, prevents an overlapping active run, persists a queued run, and dispatches work after commit. Adapters fetch provider pages; import records capture mapping, validation, and conflict outcomes.
6. **Receive events:** inbound webhooks are verified and deduplicated before the owning domain changes state. Invalid signatures and replays are rejected and audited safely.
7. **Operate and disconnect:** health, readiness, logs, alerts, and resilience views help operators resolve errors. Disconnect/revocation removes or invalidates provider access according to the provider's support and retention policy.

OAuth PKCE is conditional because provider capability varies. Synchronization is limited to operations supported by the selected provider adapter; the UI must show that capability rather than imply every provider supports every data type.


