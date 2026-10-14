# Integration Resilience & Security Hardening (Module 31)

## Executive Summary
This document outlines the architecture, implementation, and operational safeguards for **Module 31: Integration Resilience & Security Hardening** in HirrApp's Enterprise Integration Platform (`careertrack-backend`).

Module 31 implements defense-in-depth security and fault-tolerance boundaries for outbound network operations, protecting the core application from server-side request forgery (SSRF), DNS rebinding, cascading upstream outages, thread pool exhaustion, unhandled timeouts, and credential leakage across logs and error streams.

---

## 1. Existing Architecture & Reused Infrastructure
Module 31 builds on and integrates with the foundation established across Modules 1–30:
- **Authentication & Authorization**: Reuses `UserPrincipal`, `Role`, Spring Security `@PreAuthorize`, and company tenant isolation scopes.
- **Provider Adapters**: Extends `AdapterHttpClient` with non-blocking circuit breakers, bulkhead isolation, and `Redirect.NEVER` policy.
- **Webhook Delivery Engine**: Reuses `WebhookDestinationValidator`, extending destination validation with IPv6 link-local, carrier-grade NAT, and cloud metadata checks.
- **Developer Portal Sandbox**: Complements Module 30's `IntegrationApiExplorerService` strict path whitelist with network validation.
- **Token Bucket Rate Limiting**: Interoperates with `RedisRateLimitService` and `NoOpRateLimitService` bounds (50,000 buckets max, 2-minute TTL eviction).
- **Readiness & Diagnostics**: Registered as `ReadinessStatus.VERIFIED` in `IntegrationReadinessServiceImpl` roadmap under Phase 8.

---

## 2. Implemented Resilience Controls

### A. Circuit Breaker (`IntegrationCircuitBreaker`)
- **Scoping**: Scoped per provider key (e.g. `greenhouse-ats`, `workday-ats`, `slack-productivity`) or tenant-provider pair to prevent one failing upstream from affecting unrelated providers or tenants.
- **States & Lifecycle**:
  - `CLOSED`: Normal operation. Failures are tracked atomically. When consecutive failures reach the configured threshold (`failureThreshold`, default: `5`), the circuit trips to `OPEN`.
  - `OPEN`: Immediate fail-fast. All outbound requests are rejected with `CircuitBreakerOpenException` without creating sockets or consuming threads. Once `openDuration` (default: `30` seconds) elapses, the circuit automatically enters `HALF_OPEN`.
  - `HALF_OPEN`: Bounded trial execution. Allows exactly `halfOpenPermits` (default: `3`) probe calls. If all probes succeed, the circuit heals back to `CLOSED`. If any probe fails, it trips immediately back to `OPEN`.
- **Operational Management**: Managed via `IntegrationCircuitBreakerRegistry` with administrative reset and emergency trip endpoints (`/api/v1/integrations/resilience/circuits/{key}/reset` and `/trip`).

### B. Bulkhead & Concurrency Isolation (`IntegrationBulkheadService`)
- Limits concurrent outbound requests per provider via fair Semaphores (default: `10` concurrent requests).
- Saturated pools fail fast with `BulkheadFullException`, protecting the Tomcat HTTP thread pool and database connection pool from starvation when an external vendor suffers latency degradation.

### C. Timeouts & Bounded Backoff
- Outbound HTTP connections are capped at `5,000 ms` connect timeout and `8,000 ms` read timeout (`AdapterHttpClient`).
- Retries are strictly restricted to idempotent operations (`GET`, `HEAD`) up to a maximum of 2 attempts with exponential backoff and jitter. Non-idempotent mutations (`POST`, `PUT`, `DELETE`) are never retried automatically.
- `Retry-After` headers are bounded safely to avoid thread starvation or indefinite waiting.

---

## 3. Security Hardening Controls

### A. Comprehensive SSRF & Outbound Network Validation (`OutboundNetworkSecurityService`)
Before any outbound connection is opened, the destination URI and resolved IP addresses undergo validation:
1. **Scheme Restrictions**: Enforces `HTTPS` by default; plaintext `HTTP` is disabled unless explicitly permitted in isolated dev profiles via `hyrrapp.integration.outbound.allow-http: true`. Unsupported schemes (`file://`, `ftp://`, `gopher://`, etc.) are rejected immediately.
2. **Credential Sanitization in URLs**: Embedded user info credentials (`http://user:pass@host`) are blocked.
3. **Internal Hostname & Metadata Blocking**:
   - `localhost`, `*.localhost`, `*.local`, `*.internal`, `*.lan`, `*.home.arpa`.
   - Cloud metadata services: `metadata.google.internal`, `instance-data.ec2.internal`, `169.254.169.254`, `metadata.packet.net`.
4. **Port Allowlisting**: Strictly limits outbound ports to standard web ports (`80`, `443`, `8080`, `8443`). Arbitrary ports (e.g. `22`, `25`, `3306`, `5432`, `6379`) are blocked.
5. **IP Range Blocking**:
   - Loopback: `127.0.0.0/8`, `::1`.
   - RFC 1918 Private IPv4: `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`.
   - Link-Local & Cloud Metadata: `169.254.0.0/16`, `169.254.169.254`.
   - Carrier-Grade NAT (CGNAT): `100.64.0.0/10`.
   - IPv6 Link-Local (`fe80::/10`) & Unique Local Address (`fc00::/7`).
   - IPv4-Mapped IPv6: Extracts mapped bytes (`::ffff:127.0.0.1`, `::ffff:10.0.0.1`) and validates the embedded IPv4 address.
6. **Redirect Protection**: Configures Java `HttpClient` with `Redirect.NEVER` to eliminate redirect SSRF bypasses.

### B. Secret Redaction & Logging Hygiene
- Sensitive headers (`authorization`, `x-api-key`, `api-key`, `token`, `client_secret`, `cookie`, `set-cookie`) are never logged.
- Response snippets in exceptions are sanitized with regex pattern matching (`(?i)(client_secret|token|password|key)=\S+` -> `***`) and truncated to 200 characters max.

---

## 4. REST API Observability & Endpoints

| Method | Path | Required Role | Description |
|---|---|---|---|
| `GET` | `/api/v1/integrations/resilience/circuits` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN`, `COMPANY_OWNER` | List real-time state and metrics of all integration circuit breakers |
| `GET` | `/api/v1/integrations/resilience/circuits/{key}` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN`, `COMPANY_OWNER` | View specific circuit metrics (state, calls, failures, trial count) |
| `POST` | `/api/v1/integrations/resilience/circuits/{key}/reset` | `ADMIN`, `SUPER_ADMIN` | Manually reset circuit breaker back to `CLOSED` |
| `POST` | `/api/v1/integrations/resilience/circuits/{key}/trip` | `ADMIN`, `SUPER_ADMIN` | Manually trip circuit breaker to `OPEN` for emergency vendor isolation |

---

## 5. Automated Verification Results

### Module 31 Unit & Resilience Suite
- Command: `.\mvnw.cmd test "-Dtest=OutboundNetworkSecurityServiceTest,IntegrationCircuitBreakerTest,IntegrationBulkheadServiceTest,IntegrationResilienceControllerTest"`
- Results: **28 tests executed, 28 passed, 0 failures, 0 errors, 0 skipped**.
  - `OutboundNetworkSecurityServiceTest`: 14 tests covering scheme validation, user info blocking, port filtering, loopback, private IPv4, IPv6 unique local, cloud metadata, IPv4-mapped IPv6, and domain allowlists.
  - `IntegrationCircuitBreakerTest`: 7 tests covering initial `CLOSED`, threshold trip to `OPEN`, timeout transition to `HALF_OPEN`, successful trial recovery to `CLOSED`, trial failure trip back to `OPEN`, manual reset, and multithreaded concurrency safety.
  - `IntegrationBulkheadServiceTest`: 2 tests verifying permit acquisition, concurrency limits, fast-fail rejection, and permit release.
  - `IntegrationResilienceControllerTest`: 5 tests verifying list circuits, get metrics, trip, reset, and 404 handling.

### Regression Suite (Adapter & Webhook Engine)
- Command: `.\mvnw.cmd test "-Dtest=AdapterHttpClientTest,WebhookDestinationValidatorTest"`
- Results: **7 tests executed, 7 passed, 0 failures, 0 errors, 0 skipped**.

### Regression Suite (Modules 27–30)
- Command: `.\mvnw.cmd test "-Dtest=IntegrationDeveloperPortalControllerTest,IntegrationApiCatalogServiceTest,IntegrationApiExplorerServiceTest,WebhookDeveloperDocServiceTest,IntegrationCompliancePolicyServiceTest,IntegrationAuditIntegrityServiceTest,IntegrationVersioningServiceTest,IntegrationEnvironmentServiceTest"`
- Results: **34 tests executed, 34 passed, 0 failures, 0 errors, 0 skipped**.

**Total Test Suite Execution**: **69 tests passing across all touched and related components**.

---

## 6. Known Limitations & Production Guidance
1. **DNS Rebinding Consideration**: In environments without a custom DNS-pinning HTTP transport, DNS changes occurring between pre-flight validation and connection establishment remain an inherent TCP/IP characteristic. Mitigation implemented: strict validation of all resolved DNS records (`InetAddress.getAllByName`), rejection of redirects (`Redirect.NEVER`), and per-provider circuit breakers.
2. **PostgreSQL Integration Verification (Modules 20 & 21)**: Integration tests requiring an isolated PostgreSQL database remain pending until dedicated test DB credentials are provided.
3. **Calendar Integration**: Unmodified. All 0 calendar files were preserved.
4. **Module 32**: End-to-end production readiness module remains unstarted as required.
