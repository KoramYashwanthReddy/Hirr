# MODULE 45 — ATS Integrations, Webhooks & Enterprise Connectors
## Architecture & Technical Design

### 1. High-Level System Architecture

```mermaid
flowchart TB
    subgraph ExternalEcosystem [External Ecosystem]
        GH[Greenhouse Harvest v3 API]
        LV[Lever Hire v1 REST API]
        WD[Workday Recruiting REST / RaaS]
        EXT_WEBHOOK[External Webhook Consumers]
    end

    subgraph SecurityBoundary [Outbound Network Security & SSRF Protection]
        SSRF_VAL[OutboundNetworkSecurityService]
        HTTP_CLIENT[AdapterHttpClient - Redirect.NEVER]
    end

    subgraph HirrAppMonolith [HirrApp Integration Engine]
        REGISTRY[IntegrationAdapterRegistry]
        VAULT[IntegrationCredentialVaultService - AES-256-GCM]
        INST_SVC[IntegrationInstanceService]
        OUT_WEBHOOK[WebhookDeliveryService - HMAC-SHA256 v1]
        IN_WEBHOOK[InboundWebhookService - Replay & Idempotency]
        DEAD_LETTER[WebhookDeadLetter & Recovery Engine]
    end

    GH <--> HTTP_CLIENT
    LV <--> HTTP_CLIENT
    WD <--> HTTP_CLIENT

    HTTP_CLIENT --> SSRF_VAL
    SSRF_VAL --> REGISTRY
    REGISTRY --> INST_SVC
    INST_SVC --> VAULT

    OUT_WEBHOOK --> EXT_WEBHOOK
    EXT_WEBHOOK --> IN_WEBHOOK
    OUT_WEBHOOK -.->|Exhausted Deliveries| DEAD_LETTER
```

### 2. Core Architectural Components

1. **Enterprise Integration Registry (`com.hyrrapp.modules.integration`)**:
   - Manages multi-tenant integration configurations and stable UUID / numerical identifiers.
   - Lifecycle Engine enforcing state transitions: `NOT_CONFIGURED` -> `CONNECTED` -> `DEGRADED` -> `DISABLED` -> `DECOMMISSIONED`.
   - Complete credential isolation via AES-256-GCM vault storage.

2. **Provider Adapter Abstraction (`com.hyrrapp.modules.integration.adapter.providers`)**:
   - `AbstractIntegrationAdapter`: Unified base adapter establishing common metadata, error normalization, rate limiting, and telemetry.
   - `GreenhouseAtsAdapter`: Connects to Greenhouse Harvest v3 for job posts, candidates, and applications with cursor pagination.
   - `LeverAtsAdapter`: Connects to Lever Hire API v1 for postings, opportunities, and applications with offset pagination and sandbox support.
   - `WorkdayAtsAdapter`: Connects to Workday Recruiting REST / RaaS endpoints for multi-tenant job requisitions, candidate profiles, and job applications.

3. **Outbound Webhook Delivery Platform (`com.hyrrapp.modules.webhook.delivery`)**:
   - Versioned event envelope (`schema_version: "1"`, UTC ISO-8601 timestamps, redacted entity payloads).
   - Cryptographic signing: HMAC-SHA256 (`v1=<hex>`) transmitted in `X-Hyrr-Signature` and standard webhook headers.
   - Exponential backoff with jitter retry policy for transient HTTP 429, 502, 503, 504 and network timeouts.
   - Exhausted deliveries routed to durable dead-letter storage (`WebhookDeadLetter`).

4. **Inbound Webhook Verification & Processing (`com.hyrrapp.modules.integration.webhook.inbound`)**:
   - Public receiver endpoints (`/api/v1/integrations/webhooks/inbound/{provider}`).
   - Provider-specific signature verification: GitHub (`X-Hub-Signature-256`), Slack (`X-Slack-Signature`), Greenhouse (`Signature`), Lever (`X-Lever-Signature`), and Generic RFC signatures.
   - Replay protection with strict 300-second timestamp tolerance.
   - Idempotent deduplication against provider event identifiers.

5. **Outbound Network Security & SSRF Defenses (`com.hyrrapp.modules.integration.resilience`)**:
   - Strict rejection of loopback (`127.0.0.0/8`), private RFC 1918 (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), shared address space (`100.64.0.0/10`), link-local and cloud metadata (`169.254.169.254`).
   - Forced `HttpClient.Redirect.NEVER` to eliminate DNS-rebinding and redirect bypasses.
