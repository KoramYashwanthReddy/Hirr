# Microservices Migration Risk Register & Mitigation Roadmap
## Prioritized, Evidence-Backed Register of Architectural, Data, Security & Operational Risks

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-07  
**Status:** Baseline Final  

---

## 1. Risk Evaluation Framework

Risks are categorized across six architectural pillars:
- **Architecture (ARC):** Domain coupling, boundaries, and build independence.
- **Data (DAT):** Shared persistence, cross-database joins, physical foreign keys.
- **Integration (INT):** Dual writes, synchronous blocking, missing contracts.
- **Security (SEC):** Authentication bypass, token handling, tenant isolation.
- **Operations (OPS):** Tracing, telemetry, observability, disaster recovery.
- **Migration (MIG):** Strangler fig execution, frontend regression, rollback paths.

---

## 2. Prioritized Risk Register

| Risk ID | Pillar | Severity | Description & Source Evidence | Impact | Recommended Remediation Module | Blocking Status |
|---|---|---|---|---|---|---|
| **RSK-01** | **SEC** | **CRITICAL** | **Gateway Authorization Bypass:** In `GatewayDispatcherController.java`, route definition `authRequired` and `rolesAllowed` metadata are matched in `GatewayRouteRegistry`, but requests are forwarded to downstream backends without validating token claims at the gateway gate. | Unauthenticated public requests could reach downstream endpoints if services assume gateway has verified identity. | **Module 03 (Gateway Hardening & Token Translation)** | **BLOCKER for Public Traffic** |
| **RSK-02** | **DAT** | **CRITICAL** | **Shared Persistence in Local Compose:** In `docker-compose.microservices.yml`, `hyrrapp-core-backend`, `hyrrapp-billing-service`, and `hyrrapp-notification-service` share the single `hyrrapp_services` database container on port 5433 with shared `postgres` credentials. | Violates Single-Writer / Database-Per-Service invariant; allows accidental cross-domain data access. | **Module 02 (Domain Boundaries & Schema Isolation)** | **BLOCKER for Production** |
| **RSK-03** | **DAT** | **HIGH** | **Cross-Domain Physical Foreign Keys:** Monolith entities define JPA `@ManyToOne` / `@JoinColumn` across domain boundaries (e.g., `JobPosting` -> `Company`, `JobApplication` -> `JobPosting` & `User`). | Entities cannot be moved to independent services without severing object associations and foreign keys. | **Module 02 (Scalar ID Decoupling)** | Non-blocking for baseline; Blocker for Phase 3 extractions |
| **RSK-04** | **SEC** | **HIGH** | **Unsigned Payment Webhooks:** `BillingController.java` in `hyrrapp-billing-service` executes payment webhook logic without enforcing mandatory HMAC signature validation when the signature header is omitted. | Malicious actors could forge payment confirmation payloads and activate unpaid enterprise subscriptions. | **Module 03 (Security Hardening)** | **BLOCKER for Live Billing** |
| **RSK-05** | **INT** | **HIGH** | **Synchronous In-Process Side Effects:** Monolith relies on Spring `ApplicationEventPublisher` (`modules.eventbus`) for cross-module notifications and audit tracking. | Side-effects are coupled to local database transactions; failures cause entire HTTP transactions to roll back or result in dual-write loss. | **Module 05 (Transactional Outbox & Kafka Backbone)** | Blocker for Service Extraction |
| **RSK-06** | **SEC** | **MEDIUM** | **Arbitrary Notification Querying:** `NotificationController.getUserNotifications` accepts email from request params without verifying ownership against authenticated principal. | Potential horizontal privilege escalation allowing a user to read another member's alert inbox. | **Module 03 (Security Hardening)** | Must fix before go-live |
| **RSK-07** | **OPS** | **MEDIUM** | **Missing Distributed Tracing Backend:** W3C trace context headers (`traceparent`, `X-Correlation-Id`) are generated and propagated in `hyrrapp-common`, but no OpenTelemetry Collector, Jaeger, or Zipkin server is running in Compose. | Cannot visualize end-to-end distributed latency waterfalls during cross-service debugging. | **Module 15 (Observability & SRE Readiness)** | Non-blocking |
| **RSK-08** | **MIG** | **MEDIUM** | **Monolith Gateway Fallback Coupling:** All core hiring domains (`jobs`, `applications`, `interviews`, `profiles`, `search`) route to the monolith kernel at port 8081. | A failure in monolith container impacts 80% of hiring capabilities despite billing and notifications being separated. | **Modules 06–14 (Progressive Domain Extractions)** | Core Migration Focus |

---

## 3. Risk Mitigation Schedule across 50 Modules

- **Modules 01–05 (Foundation & Safety):** Resolve RSK-01 (Gateway gate), RSK-02 (Database isolation), RSK-04 (Webhook signatures), and RSK-05 (Outbox/Kafka).
- **Modules 06–25 (Core Domain Extractions):** Resolve RSK-03 (Scalar ID conversions) and RSK-08 (Progressive monolith strangulation).
- **Modules 26–50 (Resilience, SRE & Production Hardening):** Resolve RSK-06 (Caller authorization), RSK-07 (OpenTelemetry tracing), and production Kubernetes deployment.
