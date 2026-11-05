# Module 13 — Gateway Routing, Timeouts & Request Limits: Technical Specification

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal Java Platform Architect, Spring Boot Microservices Engineer, API Gateway Specialist  
**Status:** COMPLETE (Audited, Implemented & Verified)  
**Target Services:** `hyrrapp-gateway` (Edge API Gateway)  

---

## 1. Executive Summary

Module 13 establishes predictable routing, explicit connection and response timeouts, bounded HTTP input resource limits, outbound concurrency controls, safe upstream timeout handling, and consistent error envelopes across HirrApp's edge API Gateway (`hyrrapp-gateway`).

Prior to Module 13:
1. **Arbitrary Route Precedence:** `GatewayRouteRegistry` matched routes using unordered iteration over a `ConcurrentHashMap`, making routing decisions non-deterministic when multiple path patterns overlapped (e.g. `/api/v1/jobs/form/**` vs `/api/v1/jobs/**`).
2. **Hardcoded / Missing Timeouts:** Outbound calls to downstream services lacked route-specific timeout profiles. Every route inherited default client socket settings, which risked thread-pool exhaustion during slow queries or downstream outages.
3. **Absence of Request & Resource Limits:** The gateway did not enforce body size caps, URL length restrictions, or header size boundaries at the perimeter. Malicious actors could send oversized payloads, multi-megabyte JSON trees, or long headers leading to memory saturation.
4. **Unbounded Outbound Concurrency:** A slow or degraded downstream service could saturate all gateway worker threads, causing cascading platform-wide outages (lack of bulkhead isolation).
5. **Inconsistent Error Handling:** Timeouts and connectivity drops produced generic 502 Bad Gateway responses, failing to provide RFC-standard 504 Gateway Timeout semantics or correlation tracking.

Module 13 resolves each vulnerability with deterministic pattern specificity comparison, 6 distinct timeout profiles, route-specific payload size profiles (supporting 5 MB for Dynamic Job Forms and 10 MB for resume/document uploads), bounded outbound bulkhead concurrency (`GatewayConcurrencyManager`), and RFC-compliant error contracts.

---

## 2. Gateway Architecture & Routing Implementation

### 2.1 Gateway Implementation Type
The gateway is implemented as an independently deployable Spring Boot 4 service (`services/hyrrapp-gateway`) utilizing Spring MVC, `GatewayDispatcherController`, and a pre-configured `RestClient` HTTP client factory (`InternalRestClientFactory`).

### 2.2 Deterministic Route Matching & Precedence
In `GatewayRouteRegistry`, routes are evaluated using Spring's `AntPathMatcher.getPatternComparator(path)`. When an incoming URI matches multiple patterns, the comparator prioritizes:
1. Exact path matches over patterns.
2. Patterns with fewer wildcards (`*`, `**`).
3. Longer pattern prefixes over broad catch-all wildcards.

Example: A request to `/api/v1/jobs/form/12` deterministically matches `/api/v1/jobs/form/**` (Job Form Engine) rather than `/api/v1/jobs/**` (General Job Catalog).

### 2.3 Destination Validation & Anti-Open-Proxy Safeguards
The gateway enforces a strict whitelist of approved downstream target services (`properties.getApprovedTargets()`):
- Approved targets: `core`, `billing`, `notification`, `auth`, `company`, `jobs`, `application`, `interview`, `social`, `recommendation`, `search`, `governance`, `local`.
- Any route definition or request attempting to route to an unapproved external target (e.g. `malicious-proxy`) is rejected immediately at perimeter with `HTTP 502 Bad Gateway` (`GATEWAY_INVALID_TARGET`).

---

## 3. Timeout Architecture & Profiles

Timeouts are resolved per route via `GatewayPolicyResolver`:

| Profile Name | Connect Timeout | Read / Response Timeout | Target Operations |
|---|---|---|---|
| **`FAST_API`** | 1,000 ms | 2,000 ms | Authentication (`/api/auth/**`), Actuator health probes (`/actuator/**`), internal checks |
| **`STANDARD_API`** | 2,000 ms | 4,000 ms | Standard business CRUD (`/api/users/**`, `/api/jobs/**`, `/api/applications/**`) |
| **`COMPLEX_API`** | 3,000 ms | 8,000 ms | Recommendations (`/api/v1/recommendations/**`), Analytics (`/api/analytics/**`), Search |
| **`UPLOAD`** | 3,000 ms | 15,000 ms | Resume uploads (`/api/resumes/**`), Verification documents (`/api/company-verification/**`) |
| **`DOWNLOAD`** | 3,000 ms | 15,000 ms | Export reports, bulk data downloads, file streaming |
| **`WEBHOOK`** | 2,000 ms | 5,000 ms | External billing/payment webhooks (`/api/webhooks/**`) |

### Upstream Timeout Differentiation (504 vs 502)
- When a downstream service exceeds the configured read timeout, `GatewayForwardingService` detects `SocketTimeoutException` / `HttpTimeoutException` and returns **`504 Gateway Timeout`** with error code `GATEWAY_UPSTREAM_TIMEOUT`.
- When a connection cannot be established (e.g. connection refused), the gateway returns **`502 Bad Gateway`** with error code `GATEWAY_ROUTING_FAILURE`.

---

## 4. Request & Resource Limits

| Limit Category | Configured Bound | HTTP Error Code | Error Payload Code |
|---|---|---|---|
| **Auth Payloads** | 64 KB (65,536 bytes) | `413 Payload Too Large` | `PAYLOAD_TOO_LARGE` |
| **Standard API Payloads** | 1 MB (1,048,576 bytes) | `413 Payload Too Large` | `PAYLOAD_TOO_LARGE` |
| **Dynamic Job Form & Application Submissions** | 5 MB (5,242,880 bytes) | `413 Payload Too Large` | `PAYLOAD_TOO_LARGE` |
| **File Uploads (Resumes, Verification Docs)** | 10 MB (10,485,760 bytes) | `413 Payload Too Large` | `PAYLOAD_TOO_LARGE` |
| **Maximum Header Size** | 16 KB (16,384 bytes) | `431 Request Header Fields Too Large` | `HEADERS_TOO_LARGE` |
| **Maximum URI Length** | 2,048 characters | `414 URI Too Long` | `URI_TOO_LONG` |

Early rejection: If the inbound request declares a `Content-Length` header exceeding the route limit, the request is terminated immediately without buffering the request body.

---

## 5. Bounded Concurrency & Bulkhead Protection

Implemented by `GatewayConcurrencyManager`:
- **Total Gateway Concurrency:** Bounded to 200 concurrent active requests (`maxTotalConcurrentRequests = 200`).
- **Per-Target Service Concurrency:** Bounded to 50 concurrent active requests (`maxConcurrentRequestsPerTarget = 50`).
- **Acquisition Timeout:** 1,000 ms (`acquisitionTimeoutMs = 1000`).
- **Exhaustion Response:** When concurrency capacity is exhausted, the gateway immediately returns `HTTP 503 Service Unavailable` with `Retry-After: 2` and code `GATEWAY_CAPACITY_EXHAUSTED`.
- **Leak-Free Resource Release:** Permits implement `AutoCloseable` and are closed inside `finally` blocks, ensuring 100% permit release on normal completion, downstream errors, client disconnects, and timeouts.
