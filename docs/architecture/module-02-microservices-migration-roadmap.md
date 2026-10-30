# Module 02: Microservices Migration Roadmap and Phased Execution Plan

## 1. Executive Summary

This document establishes the comprehensive, dependency-aware migration roadmap for transforming HirrApp from its current **Hybrid Strangler Fig State** into a production-ready, fully decoupled microservices architecture. The plan is strictly mapped to the **fixed 50-module roadmap** across four phased implementation stages, specifying verification gates, rollback procedures, risk mitigations, and execution boundaries.

---

## 2. Fixed 50-Module Roadmap Alignment & Phased Sequencing

### Diagram 4: Dependency-Aware Migration Sequence (Modules 1–50)

```mermaid
graph TD
    subgraph Phase1 ["Phase 1: Edge, Security & Platform Foundations (Modules 1–10)"]
        M01["M01: Architecture Audit & Baseline"] --> M02["M02: Domain Boundaries & Migration Strategy"]
        M02 --> M03["M03: Service Build System & Artifact Separation"]
        M03 --> M04["M04: Service-Owned Databases & Migration Strategy"]
        M04 --> M05["M05: API Gateway & Centralized Entry-Point Security"]
        M05 --> M06["M06: Service-to-Service Auth, RBAC & Tenant Isolation"]
        M06 --> M07["M07: Centralized Configuration & Secrets Management"]
        M07 --> M08["M08: Service Discovery & Explicit Routing"]
        M08 --> M09["M09: Durable Event-Driven Communication & Event Contracts"]
        M09 --> M10["M10: Distributed Reliability Foundation"]
    end

    subgraph Phase2 ["Phase 2: Auxiliary Satellites & Messaging (Modules 11–25)"]
        M10 --> M11["M11-15: Notification Service (Data, Events, APIs, Security)"]
        M11 --> M16["M16-25: Super Admin Notification Governance, Email, Inbox & Real-Time"]
    end

    subgraph Phase3 ["Phase 3: Commercial & Core Recruitment Extraction (Modules 26–40)"]
        M16 --> M26["M26-30: Subscription, Billing, Feature Catalog & Entitlements"]
        M26 --> M31["M31-35: Recommendations, Automation, Observability & Governance"]
        M31 --> M36["M36-40: Messaging Reliability, Cache Consistency, DR & Readiness"]
    end

    subgraph Phase4 ["Phase 4: Ecosystem, Scale & Monolith Decommissioning (Modules 41–50)"]
        M36 --> M41["M41-45: Contract Evolution, Standards, Progressive Delivery & Integrations"]
        M41 --> M46["M46-50: Tenant Config, Data Portability, Supply-Chain Security & Governance"]
    end
```

---

## 3. Phase-by-Phase Execution Details

### Phase 1: Edge, Security & Platform Foundations (Modules 1–10)
- **Objective**: Establish production-ready edge ingress, identity verification, shared technical libraries, and database boundary enforcement.
- **Modules Involved**:
  - **Module 1**: Existing architecture audit and migration baseline (*COMPLETED*).
  - **Module 2**: Domain boundaries, ownership, dependencies, and migration strategy (*CURRENT*).
  - **Module 3**: Independent service build system and deployable artifact separation.
  - **Module 4**: Service-owned databases and migration strategy (Logical DB separation, dropping physical FKs).
  - **Module 5**: API gateway and centralized entry-point security (Stateless JWT parsing, header sanitization).
  - **Module 6**: Service-to-service authentication, identity propagation, RBAC, and distributed tenant isolation.
  - **Module 7**: Centralized configuration and secrets management.
  - **Module 8**: Service discovery or explicit service routing.
  - **Module 9**: Durable event-driven communication and event contracts (Kafka broker bindings).
  - **Module 10**: Distributed reliability foundation (Resilience4j circuit breakers, outbox relays).
- **Exit Gate**: All 15 services compile independently, connect to dedicated logical databases with unique credentials, and communicate via signed HMAC-SHA256 headers.

### Phase 2: Auxiliary Satellites & Messaging Platform (Modules 11–25)
- **Objective**: Fully isolate non-core peripheral services (Notifications, Email, Super Admin Governance) from the monolithic database.
- **Modules Involved**:
  - **Modules 11–15**: Notification service and its data, events, APIs, and security.
  - **Modules 16–25**: Super Admin notification governance, email delivery, inbox, scheduling, and real-time notifications.
- **Exit Gate**: All email and in-app notifications are produced exclusively via Kafka domain event subscriptions; zero direct SQL inserts into notification tables from other domains.

### Phase 3: Commercial Platform & Core Domain Extraction (Modules 26–40)
- **Objective**: Extract commercial billing, dynamic subscriptions, and core recruitment pipeline engines (Jobs, Applications, Interviews).
- **Modules Involved**:
  - **Modules 26–30**: Subscription, billing, feature catalog, entitlements, and subscription-aware policies.
  - **Modules 31–35**: Recommendations, automation, observability, and operational governance.
  - **Modules 36–40**: Messaging reliability, cache consistency, disaster recovery, end-to-end integration, and production readiness.
- **Exit Gate**: Jobs Service, Applications Service, and Interview Service handle 100% of recruitment traffic with zero runtime dependency on the monolith kernel.

### Phase 4: Ecosystem, Scale & Monolith Retirement (Modules 41–50)
- **Objective**: Finalize multi-region scalability, external ATS connectors, supply-chain SBOM security, and cleanly decommission the legacy monolith kernel.
- **Modules Involved**:
  - **Modules 41–50**: Contract evolution, developer standards, progressive delivery, integrations, tenant configuration, data portability, supply-chain security, multi-region readiness, capacity planning, and architecture governance.
- **Exit Gate**: The monolithic JAR (`target/hyrrapp.jar`) is decommissioned; all traffic routes through the Edge Gateway to autonomous microservice pods in Kubernetes.

---

## 4. Verification Gates and Quality Criteria

Every module between Module 3 and Module 50 must clear five mandatory quality gates before approval:

1. **Build Autonomy Gate**: Service must compile cleanly from its own POM directory without parent reactor intervention.
2. **Zero Shared Persistence Gate**: Service must execute against its own logical database; static code analysis must verify zero cross-service table joins.
3. **Cryptographic Security Gate**: All non-public endpoints must enforce HMAC-SHA256 signature verification with 5-minute replay prevention.
4. **Resilience & Circuit Breaking Gate**: Downstream service outage simulations must result in graceful degraded responses rather than cascading thread pool collapse.
5. **Contract Compatibility Gate**: OpenAPI and JSON Schema compatibility checks must pass without breaking existing frontend vanilla JS clients.

---

## 5. Rollback and Disaster Recovery Runbook

To guarantee zero downtime and prevent data loss during strangler-fig cutovers:

```
[ Pre-Cutover Verification ]
       │
       ▼
[ Canary Traffic Shift (10% -> Gateway) ]
       │
       ├───► If Latency > 200ms or 5xx Errors > 0.1%:
       │        └── Instant Rollback: Switch Gateway route back to Monolith Kernel (Port 8081).
       ▼
[ Full Traffic Cutover (100% -> Microservice) ]
       │
       ▼
[ Dual-Write Validation Period (48 Hours) ]
       │
       ▼
[ Final Decommissioning of Legacy Path ]
```

- **Database Rollback**: Revert application traffic to the monolithic schema; run forward-compensating DDL scripts documented in `scripts/recovery/`.
- **Event Replay**: In the event of a downstream consumer failure, reset Kafka consumer group offsets to the last verified commit timestamp and replay messages from the topic.

---

## 6. Migration Risk Register

| Risk Event | Severity | Probability | Pre-emptive Mitigation |
|:---|:---:|:---:|:---|
| **Data Sync Drift during Parallel Run** | High | Medium | Implement automated hourly reconciliation scripts comparing row counts and hash sums across monolith and service tables. |
| **Cascading Gateway Outages** | High | Low | Enforce strict Resilience4j circuit breakers and connection pool ceilings at the Edge Gateway. |
| **Developer DB Port 5432 Contamination**| Critical | Low | Enforce Docker Compose port mapping to `5433` and verify tests run against in-memory H2 or dynamic Testcontainers. |
| **Frontend Broken Navigation** | Medium | Low | Maintain stable URL paths (`/api/v1/**`) at the Gateway level; frontend JavaScript never calls service ports directly. |
| **Premature Module Implementation** | High | Low | Enforce strict PR review gates rejecting any code implementation outside the currently authorized roadmap module. |

