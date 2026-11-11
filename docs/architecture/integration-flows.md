# Integration flows

This guide describes the main integration lifecycles represented in the repository. Credentials are server-side. An integration is available only when configured and enabled; a catalog entry or UI screen does not prove that a provider is connected.

## OAuth connection and credential storage

```mermaid
sequenceDiagram
    actor Admin as Tenant administrator
    participant UI as Integration workspace
    participant API as IntegrationOAuthController
    participant State as OAuth state/transaction store
    participant Provider as OAuth provider
    participant Vault as Credential vault
    participant DB as Integration repositories

    Admin->>UI: Choose provider and request connection
    UI->>API: Start authorization for tenant/provider
    API->>State: Create state, PKCE, redirect, expiry, tenant binding
    API-->>UI: Provider authorization URL
    UI->>Provider: Redirect to consent page
    Provider-->>UI: Redirect with code and state
    UI->>API: Send callback parameters
    API->>State: Validate state, expiry, provider, and tenant
    API->>Provider: Exchange code using server-side client credentials
    Provider-->>API: Access/refresh token and granted scopes
    API->>Vault: Encrypt and store provider credentials
    API->>DB: Persist account/instance and consent metadata
    API-->>UI: Connected status and safe metadata only
```

Never return access/refresh tokens to the browser. Reject callbacks with missing, expired, reused, or mismatched state. Store granted scopes and provider identity so operators can review and revoke access.

## Webhook intake and delivery

```mermaid
flowchart LR
    Provider[External provider] --> Ingress[Webhook controller]
    Ingress --> Verify[Signature, timestamp, endpoint, tenant checks]
    Verify --> Dedupe[Persist event ID / idempotency key]
    Dedupe --> Accept[Durable accepted event]
    Accept --> Worker[Bounded async processor]
    Worker --> Domain[Owning domain transition]
    Domain --> Outbox[Outbox / delivery record]
    Outbox --> Retry[Retry and recovery policy]
    Retry --> Provider
    Verify -->|Invalid or replay| Reject[Reject and audit safely]
```

Verification must happen before side effects. Persist deduplication atomically with the accepted event; retries use bounded backoff and dead-letter/reconciliation paths. Redact signatures, secrets, and sensitive payload fields.

## Synchronization and imports

1. An authorized operator or scheduler starts a sync for a tenant/provider.
2. The service validates provider status, consent, scopes, rate limits, and configuration version.
3. A synchronization run records a run ID and checkpoint before fetching pages from the provider adapter.
4. Imported records are validated and mapped to internal resources using stable external IDs.
5. Conflicts are recorded for review; the importer must not overwrite protected tenant-owned fields silently.
6. The checkpoint advances only after the page/transaction is committed.
7. Retries resume from the durable checkpoint, and a final summary exposes counts/errors without credentials.

## Outbound provider request

```mermaid
sequenceDiagram
    participant Domain as Domain service
    participant Policy as Consent/permission policy
    participant Vault as Credential vault
    participant Adapter as Provider adapter
    participant HTTP as HTTP client / circuit breaker
    participant Provider as External system
    participant Audit as Audit and delivery records

    Domain->>Policy: Check tenant, user consent, and allowed action
    Policy-->>Domain: Allow or deny
    Domain->>Vault: Resolve scoped credential server-side
    Vault-->>Adapter: Decrypted credential in bounded execution context
    Adapter->>HTTP: Submit request with timeout and safe headers
    HTTP->>Provider: HTTPS request
    Provider-->>HTTP: Response or provider error
    HTTP-->>Adapter: Normalized result
    Adapter-->>Domain: Typed outcome
    Domain->>Audit: Store status, correlation, and redacted diagnostics
```

Apply timeouts, bounded retries, rate limits, circuit breaking, destination allowlists, and response redaction. Do not retry non-idempotent requests unless the provider supports a stable idempotency key.

## Service-to-service integration

Internal calls carry a trusted service identity and configured internal key. Public ingress strips internal headers. The receiver validates caller allowlist and key using constant-time comparison, then applies tenant context before data access. Missing configuration is a denial, not a shared development default.

## Integration support runbook

For every provider, document setup variables, required scopes, callback URL, data fields, tenant consent, key rotation, rate limits, timeout/retry policy, webhook signature method, replay strategy, data retention, and disconnect behavior. Add these details to the relevant feature's `contracts-security-data.md` without adding a sixth file.
