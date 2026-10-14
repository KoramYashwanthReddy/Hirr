# Module 30 — Integration API Documentation & Developer Portal

## 1. Executive Summary & Architecture

Module 30 provides a production-oriented, secure API Documentation and Developer Portal for HirrApp's Enterprise Integration Platform. It exposes dynamic, verified OpenAPI 3.0.3 specifications generated from actual controllers and DTOs across Modules 5–29, an SSRF-hardened interactive API Explorer sandbox, complete HMAC-SHA256 webhook developer guidelines, and verified multilingual code examples.

```
+----------------------------------------------------------------------------------------------------+
|                       HirrApp Enterprise Developer Portal & Documentation Engine                   |
|                                                                                                    |
|  [ Developer Portal UI ] ── /app/integrations/docs/                                               |
|      ├── API Reference & Searchable Catalog                                                        |
|      ├── Interactive API Explorer Sandbox (Confirmation Modals, Live HTTP Inspector)               |
|      ├── Webhook Signature Verifier Tool (HMAC-SHA256 byte-for-byte tester)                        |
|      └── Code Examples & SDK Snippets (cURL, JavaScript Fetch, Java 21 HttpClient, Python 3)       |
|                                                                                                    |
|  [ REST API Layer ] ── /api/v1/integrations/docs/**                                                |
|      ├── GET  /catalog                     ── Structured domain & endpoint dictionary              |
|      ├── GET  /openapi, /openapi.json      ── Compliant OpenAPI 3.0.3 Specification JSON           |
|      ├── GET  /stats                       ── Portal metrics (endpoints, domains, webhook events)  |
|      ├── GET  /webhooks                    ── Webhook developer specifications & event types       |
|      ├── POST /webhooks/verify-signature   ── Live HMAC-SHA256 computation & verification          |
|      ├── GET  /examples                    ── Verified multilingual code examples                  |
|      └── POST /explorer/execute            ── SSRF-guarded, rate-bounded proxy test runner         |
|                                                                                                    |
|  [ Security & Guardrails ]                                                                         |
|      ├── SSRF & Traversal Defense: Blocks absolute URLs, private IPs, and cloud metadata           |
|      ├── Path Whitelist: Strictly limited to /api/v1/integrations, webhooks, automation, eventbus  |
|      ├── State-Mutation Gatekeeping: Requires explicit confirmedMutation flag for POST/PUT/DELETE  |
|      ├── Secret Masking: Recursive redaction of passwords, tokens, API keys, and client secrets    |
|      └── Bounded Execution: 10s request timeout, 64 KiB response cap, at-least-once delivery       |
+----------------------------------------------------------------------------------------------------+
```

---

## 2. Core Capabilities

### 2.1 OpenAPI 3.0.3 Specification Engine
- Generates a fully validated OpenAPI 3.0.3 JSON document dynamically via `GET /api/v1/integrations/docs/openapi`.
- Documents all active controllers, methods, parameters, request body schemas, and response envelopes.
- Defines standard security schemes:
  - `BearerAuth`: HTTP Bearer scheme with JWT formatting for user and admin sessions.
  - `ApiKeyAuth`: API key in `X-API-KEY` header for high-throughput server-to-server microservices.
- Formats standard error response schemas (400, 401, 403, 404, 429, 500) matching `ApiResponse<T>`.

### 2.2 Comprehensive API Catalog & Groupings
The catalog groups verified endpoints into logical enterprise domains:
1. **Integration Catalog & Connectors (`/api/v1/integrations/catalog/**`)**: Connector discovery, capabilities, categories, and registered adapter drivers.
2. **Integration Core Management (`/api/v1/integrations/**`)**: Configured integration instances, lifecycle states, connectivity ping tests.
3. **Credential Vault & OAuth (`/api/v1/integrations/credentials/**`, `/oauth/**`)**: AES-256-GCM envelope credential encryption, key rotation, and OAuth 2.0 code flow with anti-CSRF state nonces.
4. **Platform API Keys (`/api/v1/integrations/api-keys/**`)**: Scoped API keys (`hr_live_...`), rate limits, masked key prefixes, and one-time secret generation.
5. **Webhooks & Delivery Engine (`/api/v1/webhooks/**`)**: Destination endpoint subscriptions, HMAC secrets, delivery attempts, and dead-letter replay recovery.
6. **Workflow Automation & Event Bus (`/api/v1/automation/workflows/**`, `/api/v1/eventbus/**`)**: Trigger-action rules and asynchronous internal event publishing.
7. **Health & Telemetry (`/api/v1/integrations/health/**`, `/analytics/**`)**: Real-time connector health probes, 24h/7d throughput, average latency, and p95 percentiles.
8. **Alerts & Incidents (`/api/v1/integrations/alerts/**`)**: Anomaly detection rules, incident acknowledgment, and resolution workflows.
9. **Environment Configuration & Promotion (`/api/v1/integrations/environments/**`, `/promote/**`)**: Multi-tenant environment isolation (`DEVELOPMENT`, `STAGING`, `PRODUCTION`) and promotion pipelines.
10. **Versioning & Change Approvals (`/api/v1/integrations/versions/**`, `/approvals/**`)**: Immutable configuration revisions with SHA-256 checksums and separation-of-duties gatekeeping.
11. **Audit, Compliance & Security Governance (`/api/v1/integrations/governance/**`)**: SOC2/GDPR compliance logs, cryptographic SHA-256 hash chaining, legal holds, and neutralized evidence export.

### 2.3 Authentication & Security Guide
- **Bearer Authentication (JWT)**: Passed as `Authorization: Bearer YOUR_ACCESS_TOKEN`. Enforces role hierarchy (`SUPER_ADMIN`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `RECRUITER`, `USER`).
- **Platform API Keys**: Passed as `X-API-KEY: hr_live_YOUR_API_KEY` or `Authorization: Bearer hr_live_YOUR_API_KEY`.
- **OAuth 2.0 Provider Connections**: State nonce validation prevents CSRF. External provider tokens are vaulted with AES-256-GCM and never returned to client browsers.
- **Multi-Tenant Row Isolation**: Server-side resolution prevents cross-tenant data leaks. Client-supplied IDs cannot override authenticated company boundaries.

### 2.4 Interactive API Explorer & Sandbox
- Provides live testing capabilities directly within the Developer Portal UI.
- **SSRF Defense**: Strictly forbids absolute URLs, directory traversals (`..`), loopback IP probes, and cloud metadata endpoints (`169.254.169.254`).
- **Path Whitelist**: Enforces that requests only target approved integration prefixes:
  - `/api/v1/integrations`
  - `/api/v1/webhooks`
  - `/api/v1/automation`
  - `/api/v1/eventbus`
- **State-Mutating Confirmation Gatekeeping**: Non-GET operations (`POST`, `PUT`, `PATCH`, `DELETE`) require an explicit confirmation modal before live execution.
- **Secret Redaction**: Recursively masks sensitive JSON attributes (`password`, `secret`, `rawApiKey`, `token`, `privateKey`, `accessToken`, `refreshToken`, `clientSecret`, `signature`, `cvv`) in response payloads.
- **Resource Bounds**: 10-second gateway timeout and 64 KiB response payload buffer cap.
- **Audit Logging**: Mutating executions are audited via `IntegrationGovernanceAuditService`.

### 2.5 Webhook Developer Documentation & Signature Verification
- Documents the exact outbound delivery specification used by `WebhookDeliveryServiceImpl`:
  - `Header: X-Hyrr-Signature: v1=<hmac_sha256_hex>`
  - `Header: X-Hyrr-Event-Id: <uuid>`
  - `Header: X-Hyrr-Delivery-Id: <uuid>`
  - `Header: X-Hyrr-Event-Type: <type>`
  - `User-Agent: HirrApp-Webhook/1`
- **Exact-byte verification**: Algorithm computes HMAC-SHA256 over raw UTF-8 request body bytes.
- **Interactive Signature Verifier**: Built-in UI calculator to test secrets against payloads and verify signature headers with constant-time equality checks.
- Complete copy-pasteable verification code snippets for Java 21, Node.js (crypto), Python 3 (hmac), and cURL.

---

## 3. REST API Reference

| HTTP Method | Route | Description | Auth Requirement |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/integrations/docs/catalog` | Retrieves domain and endpoint catalog | Public / None |
| `GET` | `/api/v1/integrations/docs/endpoints/{id}` | Retrieves metadata for a specific endpoint | Public / None |
| `GET` | `/api/v1/integrations/docs/openapi` | Downloads OpenAPI 3.0.3 specification JSON | Public / None |
| `GET` | `/api/v1/integrations/docs/openapi.json` | Alias for OpenAPI 3.0.3 JSON | Public / None |
| `GET` | `/api/v1/integrations/docs/stats` | Retrieves developer portal metrics | Public / None |
| `GET` | `/api/v1/integrations/docs/webhooks` | Webhook delivery specs & event catalog | Public / None |
| `POST` | `/api/v1/integrations/docs/webhooks/verify-signature` | Computes & verifies HMAC-SHA256 signature | Public / None |
| `GET` | `/api/v1/integrations/docs/examples` | Code snippets in cURL, JS, Java, Python | Public / None |
| `POST` | `/api/v1/integrations/docs/explorer/execute` | Executes sandbox test request with SSRF guard | Authenticated / Bearer / API Key |

---

## 4. Developer Portal UI Structure

Located at `/app/integrations/docs/`:
- `index.html`: Responsive, accessible tabbed portal with KPI overview, endpoint catalog search, authentication guide, sandbox runner, signature tester, and code examples.
- `style.css`: Dark slate enterprise design theme matching HirrApp (`#0f172a`, `#1e293b`), custom method pills, code blocks, and confirmation modals.
- `script.js`: Native JavaScript client fetching portal APIs, managing filter states, pre-populating explorer requests, executing tests, and verifying webhook signatures.
- **Cross-Navigation Integration**: Seamlessly linked across Integrations Hub, Governance (M29), Environments (M27/28), Alerts (M26), and Activity Explorer (M25).

---

## 5. Verification & Testing

### 5.1 Automated Unit & Integration Tests
Command executed:
```bash
.\mvnw.cmd test "-Dtest=com.hyrrapp.modules.integration.docs.*Test"
```
Results:
- **`IntegrationApiCatalogServiceTest`**: 5 tests passed (catalog domain completeness, endpoint lookup, OpenAPI 3.0.3 schema validation, metrics aggregation, multilingual code examples).
- **`IntegrationApiExplorerServiceTest`**: 5 tests passed (SSRF external URL blocking, cloud metadata blocking, directory traversal blocking, non-whitelisted path blocking, state-mutating confirmation enforcement).
- **`IntegrationDeveloperPortalControllerTest`**: 7 tests passed (GET catalog, GET endpoint 200/404, GET openapi, GET webhooks, POST verify signature, POST explorer execute).
- **`WebhookDeveloperDocServiceTest`**: 4 tests passed (webhook specifications, exact-byte HMAC-SHA256 verification, tampered payload detection, calculated signature without comparison).
- **Total Module 30 Tests**: 21 passed, 0 failed, 0 skipped.

### 5.2 Regression Verification (Modules 27, 28, 29)
Command executed:
```bash
.\mvnw.cmd test "-Dtest=com.hyrrapp.modules.integration.governance.*Test,com.hyrrapp.modules.integration.versioning.*Test,com.hyrrapp.modules.integration.environment.*Test"
```
Results:
- **80 tests passed, 0 failed, 0 skipped** across all governance, versioning, and environment test classes.
- Total suite passing: **101 tests**.

---

## 6. Strict Scope & Boundaries

- **Calendar Integration**: Preserved and untouched (0 calendar files modified).
- **Module 31 (Resilience & Security Hardening)**: Untouched.
- **Module 32 (Production Release Verification)**: Untouched.
- **Existing Git Changes**: Preserved across all modules.
