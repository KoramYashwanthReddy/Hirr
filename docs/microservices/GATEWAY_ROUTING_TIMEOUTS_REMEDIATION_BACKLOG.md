# Module 13 — Remediation Backlog

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal Security Architect & QA Governance Lead  
**Status:** ALL RESOLVED IN MODULE 13  
**Target:** `hyrrapp-gateway` & Microservices Platform  

---

## 1. Resolved Remediation Items

### REM-13-01: Non-Deterministic Route Matching Precedence
- **Severity:** HIGH
- **Evidence:** `GatewayRouteRegistry.matchRoute()` iterated over an unordered `ConcurrentHashMap.values()` collection.
- **Impact:** Overlapping routes (e.g. `/api/v1/jobs/form/**` and `/api/v1/jobs/**`) had non-deterministic resolution order, risking unintended permission evaluation or routing targets.
- **Remediation:** Integrated `AntPathMatcher.getPatternComparator(path)` to sort and match the most specific pattern deterministically.
- **Status:** **RESOLVED** (Verified by `testDeterministicRouteSpecificityMatching`)

### REM-13-02: Missing Upstream Response Timeout Differentiation (504 vs 502)
- **Severity:** MEDIUM
- **Evidence:** `GatewayForwardingService` caught all exceptions in a broad `catch (Exception ex)` block and returned HTTP 502 Bad Gateway with generic messages.
- **Impact:** Callers, monitoring tools, and frontend clients could not distinguish between an unreachable service (`502`) and a slow, timed-out query (`504`), breaking standard SLA tracking.
- **Remediation:** Implemented `isTimeoutException()` to inspect exception chains for `SocketTimeoutException`, `HttpTimeoutException`, and timeout keywords, returning RFC-standard `504 Gateway Timeout` with `GATEWAY_UPSTREAM_TIMEOUT`.
- **Status:** **RESOLVED** (Verified by `testUpstreamTimeoutReturns504`)

### REM-13-03: Lack of Perimeter Body Size Bounds
- **Severity:** HIGH
- **Evidence:** Gateway forwarded arbitrary request bodies without validating declared `Content-Length` or payload byte count.
- **Impact:** Attacker could upload 500 MB files or massive JSON trees to auth or CRUD routes, exhausting gateway worker memory and triggering JVM Out-Of-Memory errors.
- **Remediation:** Implemented tiered payload size limits (`AUTH: 64 KB`, `STANDARD: 1 MB`, `FORM: 5 MB`, `UPLOAD: 10 MB`) with early zero-buffer rejection for declared content length.
- **Status:** **RESOLVED** (Verified by `testAuthEndpointPayloadSizeLimitEnforcement` and `testFileUploadRoutes10MbLimit`)

### REM-13-04: Unbounded Outbound Concurrency & Bulkhead Absence
- **Severity:** HIGH
- **Evidence:** Outbound requests used unconstrained thread pools. A slow downstream service could saturate all gateway worker threads.
- **Impact:** Cascading platform-wide outage when one non-critical service slowed down.
- **Remediation:** Built `GatewayConcurrencyManager` enforcing global (200) and per-target (50) concurrency bounds with fast-failure (1,000 ms timeout) returning HTTP 503 `GATEWAY_CAPACITY_EXHAUSTED` and `Retry-After: 2`.
- **Status:** **RESOLVED** (Verified by `testOutboundConcurrencyBulkheadRejection`)

### REM-13-05: Missing URI and Header Size Boundaries
- **Severity:** LOW
- **Evidence:** Inbound requests with multi-megabyte query parameters or headers were not checked by gateway controllers.
- **Impact:** Buffer overflow attempts or slow-header attacks could bypass upstream reverse proxies.
- **Remediation:** Enforced 2,048-char URI limit (HTTP 414 `URI_TOO_LONG`) and 16 KB header size limit (HTTP 431 `HEADERS_TOO_LARGE`).
- **Status:** **RESOLVED** (Verified by `testUriTooLongRejected` and `testOversizedHeadersRejected`)

---

## 2. Follow-Up Recommendations for Later Modules

- **REC-13-01: Dynamic Job Form Schema Streaming (Module 23):**
  When extracting the Dynamic Job Form Engine to an independent microservice, ensure form attachments (> 5 MB) stream directly to S3 / Cloud Storage via presigned URLs to keep gateway memory usage low.
- **REC-13-02: OpenTelemetry Traceparent Context Injection (Module 23):**
  Full distributed tracing propagation across all downstream targets will be formally certified in Module 23.
