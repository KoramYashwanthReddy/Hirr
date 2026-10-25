# HirrApp Architecture Baseline & Technical Topology

## 1. Executive Summary

This document establishes the verified **Architecture Baseline** for HirrApp as established during **Module 01** of the Microservices Maturity Program. All details in this document are grounded in direct source code inspection, compiled artifact verification, and passing test suites.

---

## 2. Verified Repository Inventory

| Component | Repository Path | Runtime Entry Point | Build Boundary | Verified Responsibilities | Data Store / Persistence | Test Suites | Current Status | Architectural Risks |
|:---|:---|:---|:---|:---|:---|:---|:---|:---|
| **HirrApp Edge API Gateway** | `services/hyrrapp-gateway` | `com.hyrrapp.gateway.GatewayServiceApplication` | Maven child module of `services/pom.xml` (`hyrrapp-gateway.jar`) | Ingress reverse-proxy, dynamic route dispatching, hop-by-hop header stripping, `/internal/**` route blocking (403) | Stateless (Zero direct DB access) | `GatewayServiceIntegrationTest` (6 tests) | **VERIFIED** | Single point of ingress failure; circuit breaker fallback required for downstream outages. |
| **HirrApp Billing & Subscriptions** | `services/hyrrapp-billing-service` | `com.hyrrapp.billing.BillingServiceApplication` | Maven child module of `services/pom.xml` (`hyrrapp-billing-service.jar`) | Commercial pricing tiers (Free ₹1, Premium ₹5, Pro ₹15), payment webhook HMAC verification, idempotent deduplication ledger | Authoritative writer: `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `BillingServiceIntegrationTest` (7 tests) | **VERIFIED** | Shares database instance (`hyrrapp_services`) with core in transitional Compose topology. |
| **HirrApp Notification Service** | `services/hyrrapp-notification-service` | `com.hyrrapp.notification.NotificationServiceApplication` | Maven child module of `services/pom.xml` (`hyrrapp-notification-service.jar`) | Async notification dispatch, multi-channel templates (Email, SMS, Webhooks), delivery audit trail | Authoritative writer: `notification_events`, `webhook_deliveries` | `NotificationServiceIntegrationTest` (4 tests) | **VERIFIED** | Asynchronous delivery needs durable broker (Kafka/RabbitMQ) for enterprise replay in Step 4. |
| **HirrApp Common Library** | `services/hyrrapp-common` | N/A (Shared JAR) | Maven child module of `services/pom.xml` (`hyrrapp-common.jar`) | Canonical REST envelopes (`ApiResponse`, `ErrorResponse`, `PageResponse`), `InternalHmacSigner`, correlation context | Stateless | `CommonContractsAndCommunicationTest` (8 tests) | **VERIFIED** | Shared library must remain technical-only and never contain business entities. |
| **HirrApp Core Platform Kernel** | Root (`src/main/java`) | `com.hyrrapp.HyrrAppApplication` | Root standalone Maven project `pom.xml` (`target/hyrrapp.jar`) | Monolithic recruitment platform kernel: IAM, company verification, jobs, applications, interviews, recommendations | `hyrrapp` DB (local 5432) / `hyrrapp_services` (container 5433); Redis (6379) | 557 test classes in core; `BuildArchitectureBaselineTest`, `ServiceBoundaryGuardrailTest` (8 tests) | **VERIFIED** | Large blast radius; high degree of in-process coupling between modules awaiting Step 8 extraction. |

---

## 3. Current Runtime Topology

```
+-------------------------------------------------------------------------------------------------------+
| Edge Ingress Tier                                                                                     |
|   • Public Ingress Port: 8080 (hyrrapp-gateway)                                                      |
|   • Dispatches /api/v1/billing/** -> 8083 (Billing Service)                                           |
|   • Dispatches /api/v1/notifications/** -> 8082 (Notification Service)                                |
|   • Dispatches /api/** (all core domains) -> 8081 (Core Monolith)                                     |
|   • Blocks external access to /internal/** with HTTP 403 FORBIDDEN                                    |
+-------------------------------------------------------------------------------------------------------+
                                  │
         ┌────────────────────────┼────────────────────────┐
         ▼                        ▼                        ▼
+──────────────────+     +──────────────────+     +──────────────────+
| Billing Service  |     | Notification Svc |     | Core Monolith    |
| Port: 8083       |     | Port: 8082       |     | Port: 8081       |
+──────────────────+     +──────────────────+     +──────────────────+
         │                        │                        │
         └────────────────────────┼────────────────────────┘
                                  ▼
+-------------------------------------------------------------------------------------------------------+
| Inter-Service Security Tier                                                                           |
|   • Cryptographic Request Signing: HMAC-SHA256 via InternalHmacSigner                                 |
|   • Headers: X-Caller-Service, X-Internal-Timestamp, X-Internal-Signature                             |
|   • Replay Window: 300,000 ms (5 minutes) maximum allowed clock skew                                  |
|   • Constant-time verification: MessageDigest.isEqual                                                 |
|   • Fallback: X-Internal-Service-Key with constant-time byte matching                                 |
+-------------------------------------------------------------------------------------------------------+
                                  │
         ┌────────────────────────┴────────────────────────┐
         ▼                                                 ▼
+─────────────────────────────────────────+     +─────────────────────────────────────────+
| Database Tier (PostgreSQL 16)           |     | Distributed Cache Tier (Redis 7)        |
|   • Host Port 5432: Dev DB (Protected)  |     |   • Host Port 6379 / Container 6380     |
|   • Container Port 5433: hyrrapp_services|    |   • Session caching, OTP storage,       |
|     (Shared transitional instance)      |     |     rate limiting, cache invalidation   |
+─────────────────────────────────────────+     +─────────────────────────────────────────+
```

---

## 4. Verification Evidence Baseline

1. **Services Reactor Tests**:
   - Command: `./mvnw -f services/pom.xml test`
   - Result: **BUILD SUCCESS** across all 4 modules.
   - Test Counts: **25 tests run, 0 failures, 0 errors, 0 skipped** (Common: 8, Gateway: 6, Notifications: 4, Billing: 7).
2. **Core Architectural Guardrails Test**:
   - Command: `./mvnw test -Dtest=ServiceBoundaryGuardrailTest`
   - Result: **BUILD SUCCESS**.
   - Test Counts: **8 tests run, 0 failures, 0 errors, 0 skipped** (Gateway statelessness, decoupled imports, HMAC verification, replay defense, single-writer invariants).
3. **Core Build Architecture Baseline Test**:
   - Command: `./mvnw test -Dtest=BuildArchitectureBaselineTest`
   - Result: **BUILD SUCCESS**.
   - Test Counts: **3 tests run, 0 failures, 0 errors, 0 skipped** (Java 21 LTS runtime, single authoritative entry point, 15 bounded contexts).
4. **PostgreSQL Environment Safety Gate**:
   - Command: `./mvnw test -Dtest=PostgresTestEnvironmentSafetyTest`
   - Result: **BUILD SUCCESS**.
   - Test Counts: **7 tests run, 0 failures, 0 errors, 0 skipped** (Strict fail-closed protection of developer port 5432).
5. **Database Migration Governance**:
   - 67 manual SQL migration scripts verified (`V19_1__...` through `V74_1__...`).
   - Zero destructive operations (`DROP TABLE`, `DROP COLUMN`, `TRUNCATE`).
   - Monotonic ordering strictly validated.
