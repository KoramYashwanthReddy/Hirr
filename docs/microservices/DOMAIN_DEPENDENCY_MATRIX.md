# Domain Dependency Matrix & Decoupling Blueprint
## Inter-Domain Coupling Analysis, Transaction Boundaries & Microservices Decoupling Strategy

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-03  
**Module:** 02 of 50 — Domain Boundaries & Single-Writer Ownership  
**Status:** Architecture Approved  

---

## 1. Domain Coupling Analysis Overview

In the current modular monolith, multiple business domains share in-memory Spring ApplicationContext, JPA EntityGraphs, and database transactions. To successfully migrate to autonomous microservices, all inter-domain dependencies must be classified and decoupled using one of two approved patterns:
1. **Asynchronous Domain Events via Kafka (Preferred):** For side-effects, notifications, audits, search indexing, and recommendation recalculations.
2. **Synchronous OpenFeign / REST with Resilience4j Fallbacks:** For point-in-time state checks, form schema retrieval, and user identity validation.

---

## 2. Visual Domain Dependency Graphs (Mermaid)

### 2.1 Current-State Monolithic Coupling Graph
This graph reflects actual observed code coupling in `com.hyrrapp.modules.*`: direct JPA entity references, shared transaction contexts, and cross-package repository injections.

```mermaid
graph TD
    subgraph Monolith JVM & Shared PostgreSQL Schema
        U[Identity: User]
        UP[Profile: UserProfile]
        C[Company: Company]
        CM[Company: CompanyMember]
        J[Jobs: JobPosting & JobForm]
        JA[Application: JobApplication]
        INT[Interview: Interview]
        N[Notification: Notification]
        B[Billing: Subscription]
        SA[SuperAdmin / Governance]

        %% Cross-Domain JPA references
        UP -.->|@OneToOne User| U
        CM -.->|@ManyToOne User| U
        CM -.->|@ManyToOne Company| C
        J -.->|@ManyToOne Company| C
        J -.->|@ManyToOne User recruiter| U
        JA -.->|@ManyToOne User candidate| U
        JA -.->|@ManyToOne User recruiter| U
        JA -.->|@ManyToOne JobPosting| J
        INT -.->|@ManyToOne JobApplication| JA
        INT -.->|Direct repo call User| U
        B -.->|Direct query company_id| C
        N -.->|In-memory call from| JA
        N -.->|In-memory call from| INT
        SA ==>|Direct Repo Access to ALL Tables| U
        SA ==>|Direct Repo Access to ALL Tables| C
        SA ==>|Direct Repo Access to ALL Tables| J
        SA ==>|Direct Repo Access to ALL Tables| JA
    end

    classDef highRisk fill:#f9d5d5,stroke:#c0392b,stroke-width:2px;
    classDef mediumRisk fill:#fef5d1,stroke:#d4ac0d,stroke-width:1px;
    classDef criticalRisk fill:#ffb3ba,stroke:#900C3F,stroke-width:3px;
    class UP,CM,J,JA,INT highRisk;
    class N,B mediumRisk;
    class SA criticalRisk;
```

---

### 2.2 Target-State Microservices Decoupled Architecture
In the target state, all JPA cross-domain relationships are replaced by scalar surrogate keys (`userId`, `companyId`, `jobId`, `applicationId`). Cross-domain reads use OpenFeign with CircuitBreakers or asynchronous event-driven materialized views via Kafka.

```mermaid
graph TD
    subgraph Edge Layer
        GW[hyrrapp-gateway]
    end

    subgraph Core Domain Services
        ID[hyrrapp-identity-service<br/>Auth & Credentials]
        PROF[hyrrapp-profile-service<br/>Profile & Resume]
        COMP[hyrrapp-company-service<br/>Company & Workspace]
        JOB[hyrrapp-job-service<br/>Job Lifecycle & Form Engine]
        APP[hyrrapp-application-service<br/>Applications & Answers]
        INT[hyrrapp-interview-service<br/>Scheduling & Feedback]
        BILL[hyrrapp-billing-service<br/>Subscriptions & Quotas]
    end

    subgraph Event-Driven & Auxiliary Services
        KAFKA{Apache Kafka Event Bus}
        NOTIF[hyrrapp-notification-service]
        SEARCH[hyrrapp-search-service]
        RECOM[hyrrapp-recommendation-service]
        GOV[hyrrapp-governance-service]
        SOC[hyrrapp-social-service]
    end

    %% Gateway Routing
    GW --> ID
    GW --> PROF
    GW --> COMP
    GW --> JOB
    GW --> APP
    GW --> INT
    GW --> BILL

    %% Synchronous Point-in-Time Queries (OpenFeign + Resilience4j)
    APP -->|REST GET /internal/v1/jobs/{id}/form-schema| JOB
    APP -->|REST GET /internal/v1/companies/{id}/status| COMP
    INT -->|REST GET /internal/v1/applications/{id}/summary| APP
    JOB -->|REST GET /internal/v1/billing/quotas/jobs/check| BILL

    %% Asynchronous Outbox Event Streams
    ID -->|UserRegisteredEvent| KAFKA
    COMP -->|CompanyCreatedEvent| KAFKA
    JOB -->|JobPublishedEvent| KAFKA
    APP -->|ApplicationSubmittedEvent| KAFKA
    APP -->|ApplicationStageChangedEvent| KAFKA
    INT -->|InterviewScheduledEvent| KAFKA
    BILL -->|EntitlementsUpdatedEvent| KAFKA

    %% Event Consumers
    KAFKA -->|Consume & Dispatch Email/SMS| NOTIF
    KAFKA -->|Consume & Index Jobs/Profiles| SEARCH
    KAFKA -->|Consume & Vectorize Match Matrix| RECOM
    KAFKA -->|Consume & Store Audit Trail| GOV
    KAFKA -->|Follow Graph Events| SOC

    classDef serviceNode fill:#e8f8f5,stroke:#1abc9c,stroke-width:2px;
    classDef eventNode fill:#fcf3cf,stroke:#f39c12,stroke-width:2px;
    classDef edgeNode fill:#ebf5fb,stroke:#3498db,stroke-width:2px;
    class ID,PROF,COMP,JOB,APP,INT,BILL,NOTIF,SEARCH,RECOM,GOV,SOC serviceNode;
    class KAFKA eventNode;
    class GW edgeNode;
```

---

### 2.3 Migration-State (Strangler Fig Coexistence)
During migration phases, extracted services communicate back to the monolithic core via internal anti-corruption adapters while sharing event topics.

```mermaid
graph LR
    subgraph Client Traffic
        Web[Web Browser / Client]
    end

    subgraph API Gateway
        GW[hyrrapp-gateway]
    end

    subgraph Monolith Core Remaining
        MONO[HirrApp Monolith<br/>Jobs, Applications, Interviews, Profiles]
        MONO_DB[(Monolith PostgreSQL<br/>Port 5432)]
        MONO --- MONO_DB
    end

    subgraph Extracted Microservices
        EXT_ID[hyrrapp-identity-service]
        EXT_ID_DB[(Identity PostgreSQL<br/>Port 5433)]
        EXT_ID --- EXT_ID_DB

        EXT_COMP[hyrrapp-company-service]
        EXT_COMP_DB[(Company PostgreSQL<br/>Port 5433)]
        EXT_COMP --- EXT_COMP_DB
    end

    subgraph Event Infrastructure
        KAFKA[(Apache Kafka Cluster)]
    end

    Web --> GW
    GW -->|/api/v1/auth/*| EXT_ID
    GW -->|/api/v1/companies/*| EXT_COMP
    GW -->|/api/v1/jobs/*, /api/v1/applications/*| MONO

    EXT_ID -->|Outbox Events| KAFKA
    EXT_COMP -->|Outbox Events| KAFKA
    MONO -->|Outbox Events| KAFKA

    MONO -.->|OpenFeign Internal Client| EXT_ID
    MONO -.->|OpenFeign Internal Client| EXT_COMP
```

---

## 3. Comprehensive Domain-to-Domain Dependency Matrix

| Source Domain | Target Domain | Business Purpose | Data Needed | Comm Pattern | Consistency Model | Failure Handling & Fallback | Coupling Severity | Migration Path & Target Module |
|---|---|---|---|---|---|---|---|---|
| **`application`** | **`jobs`** | Verify job is active and fetch dynamic form schema for validation | `jobId`, `status`, `JobFormVersion.schemaJson` | Synchronous REST (OpenFeign) | Strong read-after-write consistency | Resilience4j CircuitBreaker (500ms timeout); Fallback: Reject submission with 503 "Job temporarily unavailable" | **HIGH** | Replace `JobPosting` entity with scalar `Long jobId`. Expose `/internal/v1/jobs/{id}/form-schema`. (Module 02 / Module 06) |
| **`application`** | **`identity`** | Link candidate and recruiter to submission record | `candidateUserId`, `recruiterUserId`, user active status | Gateway Context Header (`X-Auth-User-Id`) | Eventual for status, Immediate for Auth | Gateway validates JWT; microservice trusts authenticated header. Zero inter-service network call needed for user identity. | **HIGH** | Replace `User candidate` and `User recruiter` with scalar `Long candidateId`, `Long recruiterId`. (Module 02 / Module 07) |
| **`application`** | **`notification`** | Alert candidate of submission; alert recruiter of new applicant | `applicationId`, `candidateEmail`, `jobTitle`, `companyName` | Asynchronous Event (Kafka) | Eventual Consistency (acceptable latency: < 5s) | Transactional Outbox pattern. Kafka consumer with dead-letter queue (DLQ) and exponential backoff retry. | **MEDIUM** | Emit `ApplicationSubmittedEvent` to Kafka topic `application.lifecycle.v1`. (Module 05 / Module 08) |
| **`jobs`** | **`company`** | Validate company authorization and active status during job creation | `companyId`, `companyStatus`, `isVerified` | Synchronous REST (OpenFeign) | Read consistency | Cached read with 60s TTL in Redis. If company service down, serve from cache or fail fast. | **HIGH** | Replace `Company company` with scalar `Long companyId`. Internal endpoint `/internal/v1/companies/{id}/status`. (Module 02 / Module 06) |
| **`jobs`** | **`identity`** | Attribute job author / hiring manager | `recruiterUserId`, author identity | Gateway Context Header (`X-Auth-User-Id`) | Token-time consistency | Gateway validates JWT claims. Job service stores scalar `recruiterId`. | **HIGH** | Replace `User recruiter` with scalar `Long recruiterId`. (Module 02 / Module 06) |
| **`jobs`** | **`billing`** | Check active job posting quota before allowing job publication | `companyId`, `remainingJobSlots` | Synchronous REST (OpenFeign) | Immediate consistency | Fallback: Allow creation as `DRAFT`, block `PUBLISHED` transition until quota confirmed. | **HIGH** | Call `POST /internal/v1/billing/quotas/jobs/reserve`. Release quota on job archive. (Module 04 / Module 11) |
| **`jobs`** | **`search`** | Update search catalog when job is published or closed | Full `JobPostingDocument` (title, description, tags, salary, location) | Asynchronous Event (Kafka) | Eventual Consistency (< 2s) | Outbox event `JobPublishedEvent` or `JobClosedEvent`. Search worker updates Elasticsearch. | **LOW** | Decouple search indexing from JPA lifecycle listeners. (Module 05 / Module 12) |
| **`company`** | **`identity`** | Manage company team membership and roles | `userId`, `email`, user invitation acceptance | Gateway Context + Internal REST | Immediate for invitation, Eventual for profile details | Feign client to verify user existence on invite. Store scalar `userId` in `company_members`. | **HIGH** | Replace `User user` with scalar `Long userId`. (Module 02 / Module 07) |
| **`interview`** | **`application`** | Schedule interview round for an active job application | `applicationId`, `candidateId`, current pipeline stage | Synchronous REST (OpenFeign) | Immediate consistency | Check application stage is valid for interview. If application service down, fail scheduling with clear error. | **HIGH** | Replace `JobApplication application` with scalar `Long applicationId`. (Module 02 / Module 09) |
| **`interview`** | **`notification`** | Send calendar invitations (ICS/Google Meet) and reminders | `interviewId`, `candidateEmail`, `interviewerEmails`, `scheduledAt` | Asynchronous Event (Kafka) | Eventual Consistency | Outbox event `InterviewScheduledEvent`. Notification service generates ICS and emails asynchronously. | **MEDIUM** | Remove synchronous JavaMailSender call from InterviewService. (Module 05 / Module 08) |
| **`recommendation`**| **`jobs` & `profile`** | Calculate match score between candidate skills and job requirements | Skill tags, experience years, job requirements | Asynchronous Kafka Consumer | Eventual Consistency (Batch / Stream processing) | Materialized local read store in recommendation service. Zero direct cross-database queries. | **CRITICAL** | Eliminate cross-domain JPA joins. Ingest `ProfileUpdatedEvent` and `JobPublishedEvent`. (Module 02 / Module 10) |
| **`billing`** | **`company`** | Associate subscription and billing profile with company entity | `companyId`, company tax/billing address | Logical scalar ID (`companyId`) | Autonomous service ownership | Billing service owns `subscriptions` and `invoices` keyed by `companyId`. Zero direct DB dependency. | **LOW** | Already uses scalar `companyId`. Enforce API barrier. (Module 04 / Module 11) |
| **`social`** | **`company` & `identity`**| Manage follow graph and company reviews | `followerUserId`, `targetId`, `targetType` | Logical scalar IDs | Autonomous service ownership | Social service owns `social_connections` and `company_reviews` keyed by scalar IDs. | **MEDIUM** | Clean entity associations into scalar references. (Module 02 / Module 13) |
| **`governance`** | **ALL DOMAINS** | Platform audit logging, user moderation, content takedowns | `actorUserId`, `entityType`, `entityId`, `action`, `metadataJson` | Asynchronous Event (Kafka) | Eventual Consistency | All services publish `AuditRecordEvent` to Kafka topic `governance.audit.v1`. Governance persists to immutable log store. | **CRITICAL** | Remove direct repository access across all domain tables from SuperAdmin controllers. (Module 02 / Module 14) |

---

## 4. Transactional Boundaries & Dual-Write Elimination

In the monolith, multiple operations wrap cross-domain writes in a single `@Transactional` method:
- **Example:** In `JobApplicationService.submitApplication(...)`, the monolith:
  1. Inserts into `job_applications`.
  2. Updates `job_application_submission_ledger`.
  3. Sends an in-process Spring application event for notification.

### Microservices Target Invariant:
No distributed two-phase commit (2PC) or XA transactions.
Each microservice wraps its local database write with an **Outbox Event insertion** in the exact same local ACID transaction:
```sql
BEGIN TRANSACTION (Local PostgreSQL)
  INSERT INTO job_applications (id, job_id, candidate_user_id, status, form_version_id, form_answers_json) 
    VALUES (gen_random_uuid(), 101, 55, 'APPLIED', 2, '{"expected_salary":"150000"}');
  INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, topic, payload, created_at)
    VALUES (gen_random_uuid(), 'APPLICATION', 'app-101', 'ApplicationSubmittedEvent', 'application.lifecycle.v1', '{...}', NOW());
COMMIT TRANSACTION;
```
The `OutboxEventPublisher` polls pending outbox events using `SELECT ... FOR UPDATE SKIP LOCKED` and publishes to Apache Kafka with guaranteed at-least-once delivery.
Consumers track message IDs in `consumer_inbox` for exact-once idempotent processing.
