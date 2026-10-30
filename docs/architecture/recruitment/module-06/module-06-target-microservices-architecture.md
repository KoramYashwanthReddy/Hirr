# HirrApp — Module 06 Deliverable 2: Target Microservices Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 2 — Target Microservices Architecture & Boundary Design
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Enterprise Systems Architect
- **Status:** APPROVED / CANONICAL TARGET ARCHITECTURE

### Executive Overview
This document defines the production-grade target microservices architecture for HirrApp's recruitment platform. Rather than artificially fragmenting the system into unmanageable nano-services, the target architecture adheres to **Domain-Driven Design (DDD) Bounded Contexts** and the **Strangler Fig Migration Pattern**.

The system establishes a robust, highly modular core during Phases 1–4, and extracts independently deployable services strictly where justified by operational independence, scaling divergence, and data isolation.

---

## 2. Target Microservices System Architecture

```mermaid
graph TD
    subgraph Client Layer
        WebClients[Web Browsers / Mobile Clients]
    end

    subgraph Edge & Ingress
        Gateway[Spring Cloud Gateway / Nginx Ingress - Port 80]
        EdgeSecurity[Edge JWT Verification & Rate Limiting Filter]
    end

    subgraph Service Tier - Modular Core & Extracted Services
        subgraph Core Recruitment Monolith [HirrApp Core Services]
            Svc_Identity[Identity & Tenant Access Service]
            Svc_Jobs[Jobs & Requisitions Service]
            Svc_App[Application Lifecycle & Pipeline Service]
            Svc_Screen[Screening & Qualification Service]
            Svc_Interview[Interview Coordination Service]
            Svc_Decision[Hiring Decision Engine]
            Svc_Comms[In-App Contextual Messaging Service]
        end

        subgraph Independent Extracted Microservices
            Svc_Notification[Notification & Outbound Comms Worker]
            Svc_Analytics[Recruitment Analytics & Read-Model Service]
            Svc_Offer[Offer & Contract Management Service]
            Svc_PreHire[Pre-Hire Verification Service]
        end
    end

    subgraph Asynchronous Event Mesh
        OutboxTable[(outbox_events in PostgreSQL)]
        OutboxPoller[ReliableOutboxEventPublisher]
        EventBroker[Kafka / Redis Streams Topic Bus]
    end

    subgraph Dedicated Persistence Tier
        DB_Core[(PostgreSQL Core Database)]
        DB_Analytics[(Analytics Read Replica / ClickHouse)]
        DB_Offer[(PostgreSQL Offer Schema / Database)]
        Cache_Redis[(Redis 7 Sliding TTL Cache)]
    end

    WebClients --> Gateway
    Gateway --> EdgeSecurity
    EdgeSecurity --> Core Recruitment Monolith
    EdgeSecurity --> Svc_Offer
    EdgeSecurity --> Svc_Analytics

    Core Recruitment Monolith --> DB_Core
    Core Recruitment Monolith --> OutboxTable
    OutboxTable -.->|Poll| OutboxPoller
    OutboxPoller --> EventBroker

    EventBroker --> Svc_Notification
    EventBroker --> Svc_Analytics
    EventBroker --> Svc_PreHire
    
    Svc_Analytics --> DB_Analytics
    Svc_Offer --> DB_Offer
    EdgeSecurity --> Cache_Redis
```

---

## 3. Systematic Assessment of 15 Candidate Service Boundaries

| Candidate Service | Authoritative Domain | Data Owned | Disposition | Architectural Justification |
| :--- | :--- | :--- | :--- | :--- |
| **1. Identity & Access Management** | `identity` | `users`, `roles`, `tokens` | **RETAIN IN MONOLITH** | Critical for session validation; in-process JWT validation is fastest. |
| **2. Employer & Company Management**| `company` | `companies`, `company_members` | **RETAIN IN MONOLITH** | Authoritative tenant gate; referenced on every request. |
| **3. Job Management** | `jobs` | `job_postings`, `job_drafts` | **RETAIN IN MONOLITH** | Deep query dependencies with search and candidate browsing. |
| **4. Candidate Profile & Documents** | `candidate` | `candidate_profiles`, `resumes` | **RETAIN IN MONOLITH** | High cohesion with user account settings; low write volume. |
| **5. Recruitment Applications** | `application` | `job_applications`, `ledger` | **MODULAR MONOLITH CORE** | Core ACID engine; high data coupling with stages and jobs. |
| **6. Applicant Tracking & Pipeline** | `application` | `recruitment_stages` | **COMBINE WITH APPLICATIONS**| Stages are structural properties of applications; zero value in splitting. |
| **7. Screening & Assessment** | `recruitment` | `job_screening_criteria` | **MODULAR MONOLITH CORE** | Versioned rubrics evaluated in-process during candidate progression. |
| **8. Interview Management** | `interview` | `interviews`, `evaluations` | **MODULAR MONOLITH CORE** | Requires mutual exclusion locking during booking; sync calendar via outbox. |
| **9. Hiring Decisions & Approvals** | `recruitment` | `hiring_decisions` | **MODULAR MONOLITH CORE** | Critical governance consensus; tightly coupled with application status. |
| **10. Offer Management** | `offer` | `job_offers`, `offer_versions` | **EXTRACT (PHASE 5)** | High compliance isolation; clear bounded context; versioned state machine. |
| **11. Recruitment Communications** | `communications`| `recruitment_messages` | **RETAIN IN MONOLITH** | Low latency contextual chat anchored to application modals. |
| **12. Notification Delivery** | `notification` | `notifications`, delivery logs| **EXTRACT (PHASE 4)** | High I/O spike isolation; asynchronous event worker model. |
| **13. Recruitment Analytics & Reporting**| `analytics` | Summary rollups, funnel cache | **EXTRACT (PHASE 4)** | Read-heavy aggregations; extract to read-replica to protect transactional DB. |
| **14. Audit & Compliance** | `persistence` | `audit_logs`, cryptographic chain| **MODULAR MONOLITH CORE** | Append-only sink populated via asynchronous event consumers. |
| **15. Recruitment Workflow & Automation**| `automation` | `outbox_events`, schedulers | **MODULAR MONOLITH CORE** | Infrastructure outbox engine servicing all monolith domains. |

---

## 4. Service-Boundary Quality Rules Enforced

1. **No Shared JPA Entities:** Extracted services never share JPA entity jar libraries or database tables. Cross-service communication uses versioned REST DTOs or Protobuf/JSON domain event schemas.
2. **Zero Circular Network Dependencies:** Service dependencies must form a Directed Acyclic Graph (DAG). If Service A calls Service B, Service B can never synchronously call Service A.
3. **Single Authoritative Data Master:** Exactly one service owns the write path for any given database table. Downstream services maintain read-only projections populated via event streams.
4. **No Nano-Services:** Every extracted service must represent a substantial business capability with an independent deployment and scaling justification.

