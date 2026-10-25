# Communication Inventory

This document provides a comprehensive, source-backed inventory of synchronous and asynchronous communication paths across the HirrApp platform, covering both extracted services and the core monolith.

---

## 1. Service Communication Paths

| Communication Path | Transport | Contract | Authentication | Versioning | Failure Behavior | Idempotency | Tests & Evidence | Defect & Remediation |
|---|---|---|---|---|---|---|---|---|
| **External Client → Gateway** | HTTPS / REST | OpenAPI 3.0.3, `ApiResponse<T>`, `ErrorResponse` | Bearer JWT (HMAC-SHA256) | URI prefix `/api/v1/...` | HTTP 401/403/500, Gateway Timeout 10s | Idempotency-Key header on mutations | `GatewayRoutingIntegrationTest`, `CentralizedIamSecurityTest` | None; external clients route through gateway filters. |
| **Gateway → Monolith Services** | HTTP Reverse Proxy | Spring Cloud Gateway routes, canonical DTOs | Internal HMAC-SHA256 signature, `X-Caller-Service: hyrrapp-gateway` | Path forwarding `/api/v1/...` | Connect timeout 3s, read timeout 5s | Forwarded `Idempotency-Key` | `GatewayRoutingIntegrationTest` (6 tests) | Stripped spoofed client headers (`X-Tenant-ID`, `X-Caller-Service`). |
| **Monolith → Billing Service** | Internal REST | `SubscriptionPlanDto`, `InvoiceDto`, `EntitlementsDto` | Time-bound HMAC-SHA256 signature + `X-Internal-Nonce` | URI prefix `/internal/billing/...` | Connect timeout 3s, response timeout 5s, circuit breaker fallback | `X-Idempotency-Key` on billing charges | `BillingServiceIntegrationTest` (7 tests) | Resolved: Nonce added to prevent replay attacks within 5-min window. |
| **Monolith → Notification Service** | Internal REST | `NotificationDispatchRequest`, `EmailPayloadDto` | Time-bound HMAC-SHA256 signature + `X-Internal-Nonce` | URI prefix `/internal/notifications/...` | Bounded retries (3 attempts, exponential backoff, jitter) | Deduplication key in dispatch request | `NotificationServiceIntegrationTest` (6 tests) | Resolved: Nonce added to prevent replay attacks. |
| **Billing Webhook Provider → Billing Service** | Inbound HTTPS Webhook | Stripe / Razorpay Webhook JSON payload | HMAC signature verification (`X-Razorpay-Signature`, `Stripe-Signature`) | Provider API version header | Returns HTTP 400 on signature failure; retry by provider | Webhook transaction ID deduplication table | `BillingServiceIntegrationTest#testWebhookSignatureVerification` | None; webhook provider signatures verified with constant-time equality. |
| **Monolith Domain → Enterprise Event Bus** | In-Process Event Bus / Outbox | `EventEnvelope<T>` | Spring Security Context / Internal caller token | Envelope `eventVersion` (int) | Transactional Outbox pattern; persistent retry via `EventRetryPolicy` | `eventId` (UUIDv4) deduplication via `DefaultEventIdempotencyGuard` | `TransactionalOutboxAndInboxReliabilityTest`, `EventBusAndMessagingPlatformTest` | Resolved: `EventEnvelope<T>` made available in `hyrrapp-common` for microservices. |
| **Notification Service → Email/SMS Providers** | Outbound REST / SMTP | SendGrid / Twilio / SES REST payload | API Bearer Key / Basic Auth | Provider REST API | Exponential backoff retry, dead-letter quarantine registry | Message delivery ID logging | `NotificationDeliveryWorkflowIntegrationTest` | External provider failures quarantined in DLQ table. |
| **Super Admin → Integration API Catalog** | Public REST | OpenAPI 3.0.3 Schema JSON | Admin Bearer JWT + SuperAdmin Role | URI `/api/super-admin/docs/openapi` | HTTP 403 Forbidden on non-admin | Read-only GET idempotent | `EnterpriseApiAndEventContractTest` | None; documentation reflects controller endpoints. |

---

## 2. Protocol & Transport Matrix

| Protocol | Scope | Standard Port | Security | Primary Usage |
|---|---|---|---|---|
| **HTTPS (TLS 1.3)** | External Ingress | 443 / 8080 | TLS + Bearer JWT + CORS + CSRF | Web browser, mobile apps, SuperAdmin console |
| **HTTP/1.1 (Internal)** | Service-to-Service | 8080–8083 | Cryptographic HMAC-SHA256 + Replay Nonce | Gateway-to-service, inter-service synchronous queries |
| **Transactional Outbox / Memory Bus** | Domain Events | N/A (In-Memory / DB table) | Internal process security context | Decoupled asynchronous event delivery, idempotency tracking |
| **JDBC (PostgreSQL)** | Service-to-Database | 5432 (Test isolated) | HikariCP pool + DB role credentials | Exclusive service database access (Module 03 rules) |

---

## 3. Communication Defect & Remediation Log

1. **Replay Window Vulnerability (RESOLVED)**:
   - *Previous state*: Requests signed with `InternalHmacSigner` checked only that `|now - timestamp| <= 300_000ms`. An attacker intercepting a valid signed request could replay it multiple times within that 5-minute window.
   - *Remediation*: Implemented `ReplayNonceGuard` with atomic `ConcurrentHashMap`, capacity bounding (50,000 entries), periodic eviction, and integrated `X-Internal-Nonce` verification into `InternalServiceSecurityFilter`.
2. **Microservice Event Envelope Dependency (RESOLVED)**:
   - *Previous state*: `EventEnvelope` existed only in root monolith with dependencies on `DomainEvent`. Extracted microservices (`billing`, `notification`) could not share the canonical event envelope without coupling to monolith classes.
   - *Remediation*: Created canonical `com.hyrrapp.common.event.EventEnvelope<T>` in `services/hyrrapp-common`, equipped with `@NoArgsConstructor`, `@AllArgsConstructor`, and Jackson deserialization compatibility.
