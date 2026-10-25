# MODULE 45 — ATS INTEGRATIONS, WEBHOOKS & ENTERPRISE CONNECTORS
## Comprehensive Implementation & Architecture Audit

**Project:** HirrApp  
**Module:** 45 of 57  
**Module Name:** ATS Integrations, Webhooks & Enterprise Connectors  
**Audit Date:** 2026-10-25  
**Auditor:** Principal Enterprise Integration Architect & DevSecOps Engineer  

---

### 1. Existing Components and Actual Responsibilities

| Subsystem | Key Classes & Locations | Actual Responsibilities | Status |
|:---|:---|:---|:---|
| **Integration Instance Registry** | `IntegrationInstanceService`, `IntegrationCoreController`, `IntegrationInstanceRepository` in `com.hyrrapp.modules.integration` | Multi-tenant integration instances, lifecycle states (`DISCOVERED`, `CONFIGURING`, `CONNECTED`, `DEGRADED`, `DISABLED`, `DISCONNECTED`, `DECOMMISSIONED`, `ERROR`), tenant isolation and permission checks. | Operational |
| **Provider Adapter Registry** | `IntegrationAdapterRegistryImpl`, `IntegrationAdapter`, `AbstractIntegrationAdapter` in `com.hyrrapp.modules.integration.adapter` | Spring component auto-discovery of providers, uniqueness validation, metadata exposure, operation dispatch. | Operational |
| **Existing Adapters** | `GreenhouseAtsAdapter`, `SlackAdapter`, `GitHubAdapter`, `OpenAiScreeningAdapter`, `SmtpRelayAdapter` in `com.hyrrapp.modules.integration.adapter.providers` | Greenhouse Harvest v3 read-only sync, Slack bot messaging, GitHub VCS events, OpenAI screening, SMTP relay. | Operational |
| **Credential Vault** | `IntegrationCredentialVaultService`, `IntegrationCredentialSecret` in `com.hyrrapp.modules.integration.vault` | AES-256-GCM encryption of provider tokens and secrets, zero plaintext logging or response exposure. | Operational |
| **Outbound Webhooks** | `WebhookEndpointController`, `WebhookEndpointService`, `WebhookDeliveryServiceImpl`, `WebhookPayloadMapper`, `WebhookSignature` in `com.hyrrapp.modules.webhook` | Registration, secret rotation, HMAC-SHA256 (`v1=...`) signing, asynchronous batch dispatch, bounded retries with exponential backoff & jitter. | Operational |
| **Webhook Dead-Letter & Recovery** | `WebhookDeadLetter`, `WebhookDeadLetterRepository`, `WebhookRecoveryService`, `WebhookRecoveryController` in `com.hyrrapp.modules.webhook.recovery` | Storage of exhausted webhook deliveries, operator inspection, auditable manual replay and recovery. | Operational |
| **Inbound Webhooks** | `InboundWebhookController`, `InboundWebhookService`, `InboundWebhookVerificationService` in `com.hyrrapp.modules.integration.webhook.inbound` | Public endpoint ingest (`/api/v1/integrations/webhooks/inbound/{provider}`), HMAC verification (GitHub, Slack, Greenhouse, Generic), replay defense, idempotency check. | Operational |
| **SSRF & Network Security** | `WebhookDestinationValidator`, `OutboundNetworkSecurityService` in `com.hyrrapp.modules.integration.resilience` | Loopback, RFC 1918, RFC 6598, link-local, cloud metadata (169.254.169.254), IPv6 local, port whitelist (80, 443, 8080, 8443), redirect blocking (`Redirect.NEVER`). | Operational |
| **Data Synchronization** | `SynchronizationController`, `SyncRun`, `IntegrationSyncService` in `com.hyrrapp.modules.integration.sync` | Incremental & full sync runs, cursor tracking, error classification, retry of failed runs. | Operational |

---

### 2. Reusable Implementations and Their Locations

1. **`AbstractIntegrationAdapter`** (`com.hyrrapp.modules.integration.adapter.providers`): Canonical base class for provider adapters providing metadata building, error normalization, and standard operation routing.
2. **`OutboundNetworkSecurityService`** (`com.hyrrapp.modules.integration.resilience`): Production-grade SSRF defense used by webhooks, adapters, and API explorer.
3. **`WebhookPayloadMapper` & `WebhookSignature`** (`com.hyrrapp.modules.webhook.delivery`): Event envelope builder (`schema_version: "1"`, UTC timestamps, redacted payload data) and HMAC-SHA256 signature generator.
4. **`InboundWebhookVerificationServiceImpl`** (`com.hyrrapp.modules.integration.webhook.inbound.service.impl`): Robust inbound signature verification engine with constant-time equality and timestamp replay tolerance.
5. **`IntegrationAuthorizationService`** (`com.hyrrapp.modules.integration.permission`): Role-to-Capability and tenant context verification (`SUPER_ADMIN`, `COMPANY_ADMIN`, `RECRUITER`).

---

### 3. Missing Functionality

1. **Enterprise ATS Connectors:**
   - While Greenhouse Harvest v3 (`greenhouse-ats`) is implemented, enterprise ATS connectors for **Lever** (`lever-ats`) and **Workday** (`workday-ats`) are not yet implemented as standard adapters in `com.hyrrapp.modules.integration.adapter.providers`.
   - Inbound webhook signature verification for Lever (`X-Lever-Signature`) needs explicit handler support in `InboundWebhookVerificationServiceImpl`.
2. **Frontend Integrations Console:**
   - Company Owner feature folder `src/main/resources/static/app/company-owner/integrations/` is absent.
   - Must adhere strictly to the **4-file rule** (`integrations.html`, `integrations.css`, `integrations.js`, `integrations.api.js`).
3. **Comprehensive Verification Suite for Module 45:**
   - Need a dedicated `Module45EnterpriseIntegrationsIntegrationTest` covering the full Module 45 scope:
     - Integration registry lifecycle transitions (`NOT_CONFIGURED` -> `CONNECTED` -> `DEGRADED` -> `DISABLED` -> `DECOMMISSIONED`).
     - Adapter validation and execution for Greenhouse, Lever, and Workday.
     - Outbound webhook delivery signing and SSRF validation.
     - Inbound webhook authentication, replay checks, and idempotency.
     - Tenant isolation across integration instances.

---

### 4. Defects, Security Risks, and Incomplete Integrations

1. **SSRF Risks in External Callbacks:** Any user-configurable destination URL must be validated at runtime against DNS rebinding and redirection. `OutboundNetworkSecurityService` already configures `Redirect.NEVER`, but destination verification must occur immediately before socket connection.
2. **Sensitive Credential Exposure:** Credential fields (`apiKey`, `accessToken`, `clientSecret`) must never be returned in API response DTOs or logged in plain text. Existing `IntegrationCredentialVaultService` properly encrypts values; adapters must sanitize output parameters.
3. **Port 5432 Safety Mandate:** All integration and webhook tests must execute against in-memory H2 or mock persistence, strictly prohibiting any connection to PostgreSQL on port 5432.

---

### 5. Duplicate Implementations and Verified References

- No duplicate webhook delivery engines or integration registries detected. The existing `com.hyrrapp.modules.integration` and `com.hyrrapp.modules.webhook` are the single source of truth across the monolith.
- Reusing existing event catalog (`com.hyrrapp.modules.automation.enums.EventType`) ensures complete consistency across automated workflows and webhook deliveries.

---

### 6. Dependency Relationships

- **Module 41 (Security & RBAC):** Integrates via `UserPrincipal`, `Role`, `TenantContextHolder`, and `TenantContextDescriptor`.
- **Module 42 (Jobs Service):** Publishes `job.created`, `job.updated`, `job.published`, `job.closed` events for webhook delivery and ATS synchronization.
- **Module 44 (Applications Service):** Publishes `application.submitted`, `application.status_changed`, `application.withdrawn` events.
- **Module 32 (External Integrations):** Provides foundational inbound webhook architecture and resilience patterns.

---

### 7. Existing API and Event Contracts

#### REST API Endpoints:
- `GET /api/v1/integrations/catalog` - Discover available provider templates.
- `GET /api/v1/integrations/instances` - List tenant's configured integrations.
- `POST /api/v1/integrations/instances` - Create new integration instance.
- `POST /api/v1/integrations/instances/{id}/status` - Transition instance lifecycle state.
- `POST /api/v1/integrations/adapters/{providerId}/test-connection` - Test provider connectivity.
- `GET /api/webhooks` - List tenant's outbound webhook subscriptions.
- `POST /api/webhooks` - Register new webhook endpoint (with SSRF validation).
- `POST /api/webhooks/{id}/rotate-secret` - Rotate HMAC signing secret.
- `POST /api/v1/integrations/webhooks/inbound/{provider}` - Public inbound webhook receiver.
- `GET /api/webhooks/recovery/dead-letters` - Inspect exhausted webhook deliveries.
- `POST /api/webhooks/recovery/dead-letters/{id}/replay` - Authorized delivery redelivery.

#### Canonical Webhook Event Types:
- Jobs: `JOB_CREATED`, `JOB_UPDATED`, `JOB_STATUS_CHANGED`, `JOB_CLOSED`
- Applications: `APPLICATION_SUBMITTED`, `APPLICATION_STAGE_CHANGED`, `APPLICATION_REJECTED`
- Interviews: `INTERVIEW_SCHEDULED`, `INTERVIEW_CANCELLED`, `INTERVIEW_COMPLETED`
- Integrations: `INTEGRATION_CONNECTED`, `INTEGRATION_SYNC_COMPLETED`, `INTEGRATION_SYNC_FAILED`

---

### 8. Existing Test Coverage and Uncovered Requirements

- **Existing:** `Module32ExternalIntegrationsAndWebhooksIntegrationTest` tests GitHub, Slack, and Greenhouse webhook signature validation and generic SSRF rejection.
- **Uncovered for Module 45:**
  - `LeverAtsAdapter` and `WorkdayAtsAdapter` operations.
  - Lever inbound webhook verification with `X-Lever-Signature`.
  - Integration instance lifecycle state machine validation.
  - Outbound webhook HMAC-SHA256 signature verification against client receivers.
  - Exponential backoff retry calculation and jitter bounds.
  - Tenant boundary isolation for integration credentials and webhook endpoints.

---

### 9. Independent-Deployment Limitations Relevant to Module 45

- Currently, Module 45 shares the common Spring Boot application context and database schema with the monolith.
- While the domain boundaries (`com.hyrrapp.modules.integration` and `com.hyrrapp.modules.webhook`) are clean, complete extraction to a standalone microservice requires:
  1. Standalone Maven module (`hyrrapp-integrations-service`).
  2. Independent database schema for integration instances, vault secrets, sync runs, and webhook subscriptions.
  3. Distributed event bus (Kafka) for asynchronous domain event ingestion.
  4. OAuth callback proxy for tenant redirection.
- Status: **PARTIALLY VERIFIED** (Clean domain boundary, modular packages, but presently packaged within monolith).

---

### 10. Prioritized Implementation Plan

1. **Phase 1: Implement ATS Connectors**
   - Implement `LeverAtsAdapter` (`lever-ats`) for Lever Hire API v1.
   - Implement `WorkdayAtsAdapter` (`workday-ats`) for Workday Recruiting REST API.
   - Extend `InboundWebhookVerificationServiceImpl` with Lever webhook signature verification.
2. **Phase 2: Build Company Owner Frontend Console**
   - Create `src/main/resources/static/app/company-owner/integrations/` with exactly 4 files:
     - `integrations.html`
     - `integrations.css`
     - `integrations.js`
     - `integrations.api.js`
3. **Phase 3: Automated Test Suite**
   - Implement `Module45EnterpriseIntegrationsIntegrationTest` covering all acceptance criteria without touching port 5432.
4. **Phase 4: Documentation & Final Reporting**
   - Create architecture, contracts, provider matrix, security, recovery, data ownership, and readiness docs.
   - Update `MIGRATION_TRACKER_50_MODULES.md` row 45 to PASS.
   - Produce final execution report.
