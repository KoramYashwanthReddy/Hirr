# MODULE 04 — API CONTRACTS & EVENT ARCHITECTURE

## 1. Executive Summary

Module 04 establishes a hardened, governed, and verifiable communication architecture across the HirrApp enterprise platform. This encompasses synchronous REST APIs, internal service-to-service communication with cryptographic HMAC-SHA256 request signing and bounded replay nonce protection, canonical CloudEvents-inspired asynchronous domain-event contracts, distributed correlation and tracing context propagation, standardized sanitized error contracts, API gateway contract governance, and automated architectural guardrail verification.

The communication architecture respects the exclusive database ownership boundaries established in Module 03, strictly disallows direct cross-service database access, and enforces contract-driven communication through explicit DTOs and event envelopes.

---

## 2. Architecture Decisions Summary

| ADR ID | Decision Title | Scope | Summary & Rationale |
|---|---|---|---|
| **ADR-04-01** | Canonical REST API Response & Error Envelope | Public & Internal APIs | Standardized `ApiResponse<T>`, `ErrorResponse`, and `PageResponse<T>` wrappers. Completely eliminates stack trace leakage and database error exposure. |
| **ADR-04-02** | Cryptographic HMAC Signing with Replay Nonce Protection | Inter-Service HTTP | Internal calls (`/internal/**`) require time-bound HMAC-SHA256 signatures with constant-time equality check (`MessageDigest.isEqual`) and bounded in-memory sliding-window deduplication (`ReplayNonceGuard`, 5-minute skew, 50k entry cap) to prevent replay attacks. |
| **ADR-04-03** | CloudEvents-Inspired Event Envelope | Event Architecture | All domain and integration events across microservices and monolith follow `EventEnvelope<T>` (`eventId`, `eventType`, `eventVersion`, `occurredAt`, `producer`, `correlationId`, `causationId`, `traceId`, `tenantId`, `aggregateType`, `aggregateId`, `payload`, `metadata`). |
| **ADR-04-04** | Additive Schema Evolution & Backward Compatibility | Event Contracts | Events are versioned (`eventVersion >= 1`). Consumer deserialization ignores unknown fields (`@JsonIgnoreProperties(ignoreUnknown = true)`). Provider changes must be additive; non-additive changes require new event types. |
| **ADR-04-05** | Distributed Correlation & Trace Propagation | Observability | `CorrelationContext` extracts or generates safe alphanumeric IDs for `X-Request-ID`, `X-Correlation-ID`, and W3C `traceparent`. Automatically injected into logging MDC, REST client headers, and event envelopes. |
| **ADR-04-06** | Gateway Contract Governance & Perimeter Sanitization | Edge Gateway | `hyrrapp-gateway` strips untrusted external spoof headers (`X-Tenant-ID`, `X-Caller-Service`, `X-Internal-Key`), blocks direct external calls to `/internal/**` with HTTP 403, and injects validated correlation headers. |
| **ADR-04-07** | Strict DTO and Persistence Model Separation | Service Boundaries | Microservices communicate exclusively via DTOs and `EventEnvelope<T>`. Shared technical module `hyrrapp-common` is strictly forbidden from importing JPA entities or persistence repositories. |

---

## 3. Implementation Deliverables

1. **`ReplayNonceGuard.java`**:
   - Locations: [`services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java) and [`src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java).
   - Atomic `ConcurrentHashMap` with capacity bounding (50,000 entries), periodic eviction, and sliding-window replay attack detection.
2. **`InternalHmacSigner.java` Hardened**:
   - Locations: [`services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java) and [`src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java).
   - Added `X-Internal-Nonce` header constant, nonce-aware signature generation, and constant-time verification.
3. **`InternalServiceRequestInterceptor.java` Hardened**:
   - Generates unique nonce per request, signs outgoing requests with HMAC, and forwards correlation context and tenant headers.
4. **`InternalServiceSecurityFilter.java` Hardened**:
   - Enforces cryptographic HMAC validation and passes nonce through `ReplayNonceGuard`, rejecting duplicate requests with HTTP 403.
5. **Canonical `EventEnvelope<T>` in Common**:
   - Location: [`services/hyrrapp-common/src/main/java/com/hyrrapp/common/event/EventEnvelope.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/event/EventEnvelope.java).
   - Enables extracted microservices (`billing`, `notification`, `gateway`) to produce and consume events independently without monolith coupling.
6. **`EventEnvelope<T>` in Monolith Hardened**:
   - Added `@NoArgsConstructor`, `@AllArgsConstructor`, and non-final fields to allow seamless Jackson deserialization.
7. **Automated Guardrail & Contract Tests**:
   - [`src/test/java/com/hyrrapp/common/api/Module04ApiAndEventContractGuardrailTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/api/Module04ApiAndEventContractGuardrailTest.java)
   - [`services/hyrrapp-common/src/test/java/com/hyrrapp/common/CommonContractsAndCommunicationTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/test/java/com/hyrrapp/common/CommonContractsAndCommunicationTest.java)

---

## 4. Verification Status

| Test Suite | Location | Tests Run | Failures | Errors | Status |
|---|---|---|---|---|---|
| Extracted Services Reactor (`services/pom.xml`) | `services/` | 20 | 0 | 0 | **PASSED** |
| Root Contract & Guardrail Tests | `src/test/` | 25 | 0 | 0 | **PASSED** |
| PostgreSQL Test Environment Safety Guard | `src/test/` | - | - | - | **PROTECTED (5432 Guarded)** |
| Overall Module 04 Verification | Platform | 45 | 0 | 0 | **SUCCESS** |
