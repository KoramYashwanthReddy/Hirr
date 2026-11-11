# Integration flow

## Purpose and scope

This guide presents the feature flow in plain language and as a visual sequence. It follows the representative source path in [overview](overview.md) and [backend](backend.md). Alternate controllers may expose operations with different rules.

## Flow in plain language

1. An authorized administrator selects and configures a provider instance.
2. OAuth validates expiring state and provider/tenant binding before server-side code exchange.
3. Credentials are stored in the vault; sync/import and signed webhook paths process supported provider data.
4. The UI displays safe status and supports retry, reauthorization, or disconnect when available.

### Source handoffs

1. **Start:** `frontend/app/integrations/index.html` leads into `IntegrationOAuthController`.
2. **Rules:** `IntegrationOAuthController` delegates business decisions to `IntegrationOAuthServiceImpl`.
3. **Data:** the service reads or updates `IntegrationOAuthTransactionRepository`; transaction and ownership rules are enforced by the implementation.
4. **Return:** the endpoint maps the domain outcome to a response. Validation and authorization errors stop before protected changes.
5. **Optional work:** integrations and events run only where configured; asynchronous operations must expose durable status.

### UI entry points

- `frontend/app/integrations/index.html`
- `frontend/app/integrations/ui/integration-design-system.css`
- `frontend/app/integrations/ui/integration-components.js`
- `frontend/app/integrations/script.js`
- `frontend/app/integrations/readiness/style.css`
- `frontend/app/integrations/readiness/script.js`

### Backend entry points

- `ImportHistoryController.java`
- `InboundWebhookController.java`
- `IntegrationAdapterController.java`
- `IntegrationAlertController.java`
- `IntegrationAnalyticsController.java`
- `IntegrationCatalogController.java`
- `IntegrationChangeApprovalController.java`
- `IntegrationCommunicationController.java`
- `IntegrationConsentController.java`
- `IntegrationCoreController.java`
- `IntegrationCredentialVaultController.java`
- `IntegrationDeveloperPortalController.java`
- `IntegrationEnvironmentConfigController.java`
- `IntegrationEnvironmentController.java`
- `IntegrationGovernanceController.java`

### Provider and event hooks

- `IntegrationReadinessServiceImpl.java`
- `SmtpRelayAdapter.java`

## Visual flow

This diagram follows the same action as the numbered walkthrough. Optional work is conditional on configuration; the error branch returns a safe failure response.

```mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as IntegrationOAuthController
    participant Guard as Validation and access policy
    participant Logic as IntegrationOAuthServiceImpl
    participant Store as IntegrationOAuthTransactionRepository
    participant DB as Database or read model
    participant Hook as Optional configured integration/event

    Caller->>UI: Start feature action
    UI->>Client: Submit command or query
    Client->>Entry: Send request with identity/correlation context
    Entry->>Guard: Validate input, identity, tenant, permission, and state
    alt Invalid request or denied caller
        Guard-->>Entry: Reject before protected operation
        Entry-->>Client: Safe error response
        Client-->>UI: Show validation/access outcome
    else Request is accepted
        Guard-->>Entry: Allow operation
        Entry->>Logic: Invoke feature rule
        Logic->>Store: Read or persist feature state
        Store->>DB: Execute repository operation
        DB-->>Store: Persisted state or conflict
        Store-->>Logic: Return domain records
        opt Side effect configured for this operation
            Logic->>Hook: Dispatch provider/event with correlation
            Hook-->>Logic: Accepted, failed, or retryable outcome
        end
        Logic-->>Entry: Domain result and durable status
        Entry-->>Client: Response DTO or operation status
        Client-->>UI: Render result and next permitted action
    end
```

## Provider connection and data lifecycle

This integration-specific path expands the generic request sequence above. It applies only to provider capabilities that are configured and supported by the selected adapter.

1. An authorized tenant administrator creates a provider instance and selects the available capabilities.
2. The OAuth service creates an expiring, tenant-bound transaction and redirects the administrator to provider consent.
3. The callback validates state and expiry, exchanges the code server-side, and stores tokens through the credential vault. Only safe connection metadata returns to the browser.
4. A synchronization request checks tenant ownership, provider status, granted scopes, and supported operation. It avoids a duplicate active run and dispatches work after the run record commits.
5. The adapter fetches provider records; import items record mapping, validation, conflicts, and outcomes. Checkpoints advance only with committed work.
6. Inbound webhooks verify signature, timestamp, and event identity before deduplication and domain processing.
7. Operators inspect durable status and retry/reconcile recoverable failures. Disconnect/revocation invalidates provider access according to provider support and retention policy.

```mermaid
sequenceDiagram
    actor Admin as Tenant administrator
    participant UI as Integrations workspace
    participant Core as IntegrationCoreController
    participant OAuth as IntegrationOAuthController / IntegrationOAuthServiceImpl
    participant Tx as IntegrationOAuthTransactionRepository
    participant Provider as External provider
    participant Vault as IntegrationCredentialVaultServiceImpl
    participant Sync as SynchronizationServiceImpl / worker
    participant Import as ImportItemRepository
    participant Verify as InboundWebhookVerificationServiceImpl
    participant Domain as Owning business domain

    Admin->>UI: Select provider and configure instance
    UI->>Core: Create tenant-scoped instance
    Core-->>UI: Safe instance status and capabilities
    Admin->>UI: Connect provider account
    UI->>OAuth: Start authorization
    OAuth->>Tx: Store expiring state and tenant binding
    OAuth-->>UI: Provider authorization URL
    UI->>Provider: Redirect to consent
    Provider-->>UI: Return authorization code and state
    UI->>OAuth: Submit callback
    OAuth->>Tx: Validate state, expiry, provider, and tenant
    OAuth->>Provider: Exchange code server-side
    Provider-->>OAuth: Tokens and granted scopes
    OAuth->>Vault: Encrypt and store credentials
    OAuth-->>UI: Safe connected status
    Admin->>UI: Start supported synchronization
    UI->>Sync: Authorize instance and queue run
    Sync->>Provider: Fetch provider records
    Provider-->>Sync: Paged external data
    Sync->>Import: Save mapped items, conflicts, and outcomes
    Provider->>Verify: Send signed event
    Verify->>Verify: Verify signature, timestamp, and event identity
    Verify->>Domain: Apply accepted event once
    Admin->>UI: Review run status or recover failure
```

The provider lifecycle must remain tenant-scoped from setup through disconnect. OAuth tokens never enter browser responses; imported records and webhook events must be idempotent and traceable by correlation/run/event identifiers. See [integration architecture](../../architecture/integration-flows.md) for retry, webhook delivery, outbound request, and service-to-service details.

## Failure and recovery

- Invalid input, missing identity, authorization failure, or tenant mismatch returns a safe error before protected state changes.
- Concurrent updates and duplicate submissions follow feature-specific version/idempotency rules; re-read state before retrying.
- Optional provider/event failures remain pending or failed when asynchronous and follow the owning integration retry/reconciliation policy.
- Use the request/correlation ID to trace UI, API, persistence, and provider work. Do not log credentials or sensitive payloads.

## Related documentation

- [Feature overview](overview.md)
- [Backend implementation and endpoint inventory](backend.md)
- [UI entry points](ui.md)
- [Contracts, security, and data](contracts-security-data.md)
- [Improvements and delivery plan](improvements.md)
