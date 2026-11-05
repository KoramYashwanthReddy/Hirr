# Module 02: Dependency Mapping and Decoupling Strategy

## 1. Executive Summary

This document presents the complete dependency analysis for HirrApp, contrasting the current in-process couplings inside the **Monolithic Kernel** with the decoupled, asynchronous-first communication topology of the **Target Microservices Architecture**. It includes a comprehensive dependency inventory, identifies existing architectural blockers, evaluates circular dependency risks, and establishes the dependency removal strategy across the 50-module roadmap.

---

## 2. Current Architecture Dependency Map (Monolithic Kernel)

### Diagram 3: Domain Dependency Graph & In-Process Couplings (Current State)

```mermaid
graph TD
    subgraph MonolithKernel ["Monolithic Kernel In-Process Couplings (src/main/java)"]
        Auth["com.hyrrapp.modules.auth<br/>(User, Token)"]
        Company["com.hyrrapp.modules.company<br/>(Company, Member)"]
        Jobs["com.hyrrapp.modules.jobs<br/>(JobPosting)"]
        Apps["com.hyrrapp.modules.application<br/>(JobApplication)"]
        Interviews["com.hyrrapp.modules.interview<br/>(Interview, Scorecard)"]
        Billing["com.hyrrapp.modules.billing<br/>(Subscription, Quota)"]
        Notifs["com.hyrrapp.modules.notification<br/>(Notification)"]
        Recruit["com.hyrrapp.modules.recruitment<br/>(Offer, Decisions)"]
        EventBus["com.hyrrapp.common.event<br/>(EnterpriseEventBus)"]
    end

    %% In-process cross-domain Java injections and foreign keys
    Jobs -->|Direct SQL Join / FK| Company
    Apps -->|Direct SQL Join / FK| Jobs
    Apps -->|Direct SQL Join / FK| Auth
    Interviews -->|Direct SQL Join / FK| Apps
    Interviews -->|Direct Bean Injection| Auth
    Recruit -->|Bidirectional Circular Reference| Apps
    Apps -->|Direct Call| Recruit
    Jobs -->|Direct Bean Call| Billing
    Apps -->|In-Process Event| EventBus
    Jobs -->|In-Process Event| EventBus
    Interviews -->|In-Process Event| EventBus
    EventBus -->|In-Memory Execution| Notifs

    classDef problematic fill:#FFCCCC,stroke:#CC0000,stroke-width:2px;
    class Jobs,Apps,Interviews,Recruit problematic;
```

### Analysis of Problematic In-Process Couplings:
1. **Recruitment <-> Application Bidirectional Coupling**:
   - `com.hyrrapp.modules.application.service.ApplicationLifecycleService` directly calls `com.hyrrapp.modules.recruitment.service.HiringDecisionService`.
   - Simultaneously, `com.hyrrapp.modules.recruitment.service.JobOfferService` injects `com.hyrrapp.modules.application.repository.JobApplicationRepository`.
   - *Resolution*: Consolidate offers and hiring decisions directly inside `hyrrapp-applications-service`.
2. **Jobs -> Billing Synchronous Quota Consumption**:
   - In `JobLifecycleServiceImpl.java`, publishing an active job invokes `EntitlementEvaluationService` directly in the same database transaction.
   - *Resolution*: Decouple into a dedicated REST pre-flight quota reservation with idempotent outbox confirmation.
3. **Physical SQL Foreign Keys in `schema.sql`**:
   - `job_applications` carries physical constraints referencing `job_postings.id` and `users.id`.
   - *Resolution*: Migrate physical foreign keys to logical scalar IDs (`jobId: Long`, `candidateId: Long`) with application-level referential integrity checks.

---

## 3. Proposed Target Architecture Dependency Map

```mermaid
graph TD
    subgraph IngressLayer ["Ingress Layer"]
        Gateway["hyrrapp-gateway (8080)"]
    end

    subgraph AutonomousServices ["Autonomous Domain Microservices (Target State)"]
        Identity["hyrrapp-identity-service"]
        Profile["hyrrapp-profile-service"]
        Company["hyrrapp-company-service"]
        Jobs["hyrrapp-jobs-service"]
        Apps["hyrrapp-applications-service"]
        Interview["hyrrapp-interview-service"]
        Billing["hyrrapp-billing-service"]
        Notification["hyrrapp-notification-service"]
        Social["hyrrapp-social-service"]
        Messaging["hyrrapp-messaging-service"]
        Recs["hyrrapp-recommendation-service"]
        Search["hyrrapp-search-service"]
        Governance["hyrrapp-governance-service"]
    end

    subgraph SharedInfra ["Shared Foundations & Message Bus"]
        Common["hyrrapp-common (JAR)"]
        Kafka["Apache Kafka Event Bus"]
    end

    %% Ingress routes
    Gateway --> Identity
    Gateway --> Profile
    Gateway --> Company
    Gateway --> Jobs
    Gateway --> Apps
    Gateway --> Interview
    Gateway --> Billing
    Gateway --> Notification
    Gateway --> Social
    Gateway --> Messaging
    Gateway --> Recs
    Gateway --> Search
    Gateway --> Governance

    %% Shared Library Dependency (Downstream Only)
    Identity --> Common
    Profile --> Common
    Company --> Common
    Jobs --> Common
    Apps --> Common
    Interview --> Common
    Billing --> Common
    Notification --> Common
    Social --> Common
    Messaging --> Common
    Recs --> Common
    Search --> Common
    Governance --> Common

    %% Synchronous REST (Strictly bounded, HMAC-signed)
    Jobs -->|Sync REST /quotas/consume| Billing
    Apps -->|Sync REST /jobs/{id}/eligibility| Jobs

    %% Asynchronous Events (Durable via Kafka)
    Identity -.->|UserRegisteredEvent| Kafka
    Jobs -.->|JobPublishedEvent| Kafka
    Apps -.->|ApplicationSubmittedEvent| Kafka
    Apps -.->|OfferExtendedEvent| Kafka
    Interview -.->|InterviewScheduledEvent| Kafka
    Billing -.->|PlanUpgradedEvent| Kafka

    Kafka -.-> Notification
    Kafka -.-> Recs
    Kafka -.-> Search
```

---

## 4. Critical Dependency Inventory & Decoupling Strategy

| Source Component | Target Component | Dependency Type | Existing Evidence | Target Relationship | Decoupling Strategy | Responsible Module |
|:---|:---|:---:|:---|:---:|:---|:---:|
| `ApplicationLifecycleService` | `HiringDecisionService` | Direct Java injection | `src/.../application/service/` | Consolidated | Merge offer & hiring decision workflows inside `hyrrapp-applications-service`. | Module 31 |
| `ApplicationSubmissionService` | `JobPostingRepository` | Cross-domain JPA repository | `ApplicationSubmissionServiceImpl.java` | Synchronous REST | Call `GET /internal/v1/jobs/{id}/eligibility` via `InternalRestClientFactory` with circuit breaker. | Module 32 |
| `JobLifecycleServiceImpl` | `EntitlementEvaluationService` | Cross-domain service call | `JobLifecycleServiceImpl.java` | Synchronous REST | Call `POST /internal/v1/billing/quotas/consume` with idempotent transaction token. | Module 26 |
| `InterviewSchedulingService` | `JobApplicationRepository` | Cross-domain JPA repository | `InterviewSchedulingServiceImpl.java` | Async Event / REST | Query stage via `GET /internal/v1/applications/{id}/stage` or cache state via `StageChangedEvent`. | Module 37 |
| `NotificationEventConsumer` | In-memory `EnterpriseEventBus` | In-process Spring event bus | `EnterpriseEventBus.java` | Kafka Event Stream | Bind event publishing and consumption to Kafka topic `hirr.notifications.inbound`. | Module 9, 11 |
| `schema.sql` (Monolith) | Cross-domain Foreign Keys | Relational database constraints | `schema.sql` lines 8760-8805 | Logical Scalar IDs | Drop physical SQL constraints; enforce referential validity via application validation logic. | Module 4 |
| `docker-compose.microservices` | Shared PostgreSQL DB | Shared database instance | `docker-compose.microservices.yml:15-34` | Separate Logical DBs | Provision distinct PostgreSQL databases (`jobs_db`, `apps_db`, `billing_db`) with isolated users. | Module 4 |
| `RedisRateLimitService` | Shared Redis Cache Keys | Global key prefix | `RedisConfig.java` | Isolated Namespaces | Enforce strict per-service key prefixes (`hirr:rate:jobs:`, `hirr:rate:apps:`). | Module 10 |

---

## 5. Circular Dependency Verification

### 1. Maven Project Relationships
- Verified via `mvn -f services/pom.xml test-compile`: All 15 child microservices depend strictly downstream on `hyrrapp-common`. None of the child services depend on each other.
- **Circular Dependency Status: ZERO in Maven.**

### 2. Spring Application Context
- Spring Boot 4.1.1 strictly prohibits circular bean injection by default (`spring.main.allow-circular-references=false`). All 15 microservices start up with zero circular bean errors.
- **Circular Dependency Status: ZERO in Microservices Reactor.**

### 3. Monolithic Kernel Code
- In `src/main/java/com/hyrrapp/modules`, logic between `application` and `recruitment` forms a circular business loop across stage transitions and offer acceptance.
- **Resolution**: This loop is dismantled in Module 31 by absorbing the offer lifecycle into the Applications Service boundary.

---

## 6. Dependencies Blocking Independent Deployment

Three primary constraints currently prevent full runtime independence of all 15 services:

1. **Shared Database Instance**:
   - In `docker-compose.microservices.yml`, all services share `hyrrapp_services`. A schema migration in one service risks locking tables or starving Hikari connection pools for others.
2. **Missing Production Kafka Broker Bindings**:
   - Although `kafka-services:9092` is defined in Docker Compose, the running code relies on `EnterpriseEventBus` in memory. If a service restarts, unconsumed in-memory events are lost.
3. **Gateway Route Hardcoding**:
   - `GatewayRouteRegistry.java` statically registers downstream service URLs. Dynamic discovery or Kubernetes DNS service routing is required to support independent autoscaling.

