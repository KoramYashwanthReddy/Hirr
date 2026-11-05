# HirrApp Microservices Golden Path & Service Lifecycle Standard

## 1. Golden Path Architectural Vision

The **HirrApp Golden Path** is the officially supported, frictionless, and secure route for engineers to build, test, deploy, and operate microservices within the HirrApp ecosystem.

Rather than imposing bureaucratic approval hurdles or forcing every service into an identical mold, the Golden Path:
1. Provides pre-architected, production-ready templates with secure defaults.
2. Automates repetitive scaffolding and compliance checks.
3. Leaves developers free to focus on unique domain business logic.
4. Prevents common architectural failures (e.g. cross-service database access, unauthenticated internal endpoints, missing correlation IDs).

---

## 2. The 17-Step Standard Service Lifecycle

Every new service introduced into the HirrApp microservices ecosystem must traverse the following seventeen stages:

```mermaid
flowchart TD
    subgraph Architecture & Boundaries
        S1[1. Define Domain Responsibility] --> S2[2. Confirm Service Boundary]
        S2 --> S3[3. Identify Dependencies & Consumers]
        S3 --> S4[4. Define API & Event Contracts]
        S4 --> S5[5. Define Data Ownership & Schema]
        S5 --> S6[6. Select Infrastructure Options]
    end
    
    subgraph Implementation & Scaffolding
        S6 --> S7[7. Provision via Template Generator]
        S7 --> S8[8. Configure Environment Settings]
        S8 --> S9[9. Implement Domain Logic]
        S9 --> S10[10. Apply Security & Validation]
        S10 --> S11[11. Implement Test Layers]
    end
    
    subgraph Verification & Release
        S11 --> S12[12. Verify Independent Build & Jar]
        S12 --> S13[13. Validate Container & Probes]
        S13 --> S14[14. Verify Metrics & Tracing]
        S14 --> S15[15. Run Contract & Regression Checks]
        S15 --> S16[16. Author Operational Runbook]
        S16 --> S17[17. Architectural Review & Release]
    end
```

### Detailed Lifecycle Stages:
1. **Define Domain Responsibility**: Identify the specific single responsibility of the service. If the capability naturally belongs to an existing domain (e.g. notification preferences belonging to `hyrrapp-notification-service`), do not create a separate microservice.
2. **Confirm Service Boundary**: Ensure high cohesion and loose coupling. Check that the service will not require synchronous cross-service distributed transactions.
3. **Identify Producers, Consumers & Dependencies**: Document all upstream services calling this API, downstream APIs called, and events emitted or consumed.
4. **Define API & Event Contracts**: Draft OpenAPI 3.0 specs and JSON Schemas (Draft 2020-12) under `/contracts`. Confirm backward compatibility rules.
5. **Define Data Ownership**: Formulate the dedicated PostgreSQL schema or determine if the service is stateless. Cross-service database joins are strictly prohibited.
6. **Select Infrastructure Integrations**: Evaluate if Redis caching, distributed locking, or message broker transports are legitimately required.
7. **Generate Service from Approved Template**: Execute `scripts/provision-microservice.ps1` to scaffold the project structure.
8. **Configure Environment Settings**: Define externalized variables in `application.yaml`, `application-test.yaml`, and sanitized `.env.example`.
9. **Implement Domain Behavior**: Develop entities, DTOs, repositories, services, and REST controllers.
10. **Add Security & Validation**: Wire JWT filter, internal HMAC authentication, Jakarta validation (`@Valid`), and tenant context propagation.
11. **Add Tests**: Write unit tests, MockMvc controller tests, JPA slice tests, and contract compatibility tests.
12. **Verify Independent Build & Packaging**: Ensure `mvn clean package -pl hyrrapp-<domain>-service` produces an executable fat-jar cleanly.
13. **Validate Deployment Configuration**: Check Dockerfile container healthcheck, memory limits, and non-root user execution.
14. **Verify Health & Observability**: Test `/actuator/health/liveness`, `/actuator/health/readiness`, Prometheus metrics, and W3C trace propagation.
15. **Run Compatibility & Regression Checks**: Run full reactor regression suite to verify zero side-effects across existing microservices.
16. **Document Operational Requirements**: Create service `README.md` and troubleshooting runbook.
17. **Architectural Review & Release**: Complete peer review and promote through deployment environments.

---

## 3. Service Classification & Topology Models

Services are categorized into well-defined architectural archetypes to prevent over-engineering:

| Service Archetype | Persistence | Redis Cache | HTTP Listener | Message Broker | Packaging | Canonical Example |
|:---|:---|:---|:---|:---|:---|:---|
| **Core Domain Service** | PostgreSQL (Dedicated) | Optional | Spring WebMVC (REST) | Optional (Events) | Executable Fat JAR | `hyrrapp-billing-service`, `hyrrapp-jobs-service` |
| **Edge API Gateway** | None (Stateless) | Redis (Rate Limiting) | Spring WebMVC / Netty | None | Executable Fat JAR | `hyrrapp-gateway` |
| **Event & Notification Service** | PostgreSQL (Dedicated) | Redis (Locking/Cache) | Spring WebMVC (SSE/WS) | Active (Pub/Sub) | Executable Fat JAR | `hyrrapp-notification-service` |
| **Scheduled Worker Service** | PostgreSQL (Dedicated) | Redis (Leader Lock) | Actuator Only | Optional | Executable Fat JAR | Batch reconciliation engines |
| **Shared Java Library** | None | None | None | None | Standard Library JAR | `hyrrapp-common` |

---

## 4. Default vs. Optional Feature Matrix

The table below governs what features are included in the default microservice template versus what is enabled only on explicit demand:

| Feature / Capability | Default Template Status | Enabling Condition / Architectural Criteria |
|:---|:---|:---|
| **Java 21 LTS** | **MANDATORY** | All HirrApp services run on OpenJDK 21. |
| **Maven Parent Integration** | **MANDATORY** | Must inherit from `hyrrapp-services-aggregator`. |
| **`hyrrapp-common` Dependency** | **MANDATORY** | Provides canonical `ApiResponse`, `ErrorResponse`, and correlation context. |
| **Externalized Configuration** | **MANDATORY** | Configuration via YAML and environment variables. |
| **Jakarta Validation** | **MANDATORY** | `@Valid`, `@NotNull`, `@Size` on all inbound payloads. |
| **Spring Security & JWT** | **MANDATORY** | Stateless JWT parsing and internal HMAC token validation. |
| **W3C Trace & MDC Logging** | **MANDATORY** | Automatic correlation IDs (`traceId`, `tenantId`, `corrId`). |
| **Health & Readiness Probes** | **MANDATORY** | Kubernetes-compatible `/actuator/health/liveness` and `/readiness`. |
| **Unit & MockMvc Tests** | **MANDATORY** | Coverage for controllers, services, and error handling. |
| **Containerization (Dockerfile)** | **MANDATORY** | Eclipse Temurin 21-jre-alpine with unprivileged user `10001`. |
| **PostgreSQL & Spring Data JPA** | **OPTIONAL** | Only if the service owns and manages persistent state. |
| **Redis Caching & Locking** | **OPTIONAL** | Only if distributed caching, rate-limiting, or locking is justified. |
| **WebSocket / SSE Transport** | **OPTIONAL** | Only for services with real-time push requirements. |
| **Email / SMS Dispatch** | **OPTIONAL** | Restricted to notification and communication domains. |
| **Frontend Assets** | **OPTIONAL** | Frontend interfaces belong in `frontend/`; backend services serve JSON APIs. |

