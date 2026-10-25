# Service-to-Service Communication Matrix
## Comprehensive Mapping of Inter-Service Communication Patterns, Consistency Models, and Resilience Safeguards

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-COMM-MATRIX  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Communication Architecture Taxonomy

HirrApp microservices employ two primary communication paradigms based on consistency and latency requirements:

```mermaid
flowchart LR
    subgraph Synchronous Point-in-Time Path
        A[Consumer Service] -->|REST /internal/v1/*<br/>OpenFeign + Resilience4j| B[Provider Service]
        B -->|Immediate Response| A
    end

    subgraph Asynchronous Event-Driven Path
        C[Producer Service] -->|1. Local Outbox Insert| CDB[(Service DB)]
        CDB -->|2. Outbox Relay| K[Apache Kafka]
        K -->|3. Consume & Inbox Deduplication| D[Consumer Service]
    end
```

1. **Synchronous REST (OpenFeign):** Reserved strictly for read-only validation or immediate pre-condition checks where stale data cannot be tolerated (e.g. checking dynamic form schema or verifying active subscription quota).
2. **Asynchronous Domain Events (Apache Kafka):** Used for all side effects, notifications, status updates, search indexing, and projection updates.

---

## 2. Master Inter-Service Workflow Matrix

| Workflow ID | Initiating Workflow | Source Domain | Target Domain | Contract ID | Mode | Data Required | Consistency Requirement | Timeout & Failure Fallback | Idempotency Key |
|---|---|---|---|---|---|---|---|---|---|
| **WF-01** | User Registration & Profile Bootstrap | `hyrrapp-identity-service` | `hyrrapp-profile-service` | `EVT-IAM-001` (`user.registered`) | **Async (Kafka)** | `userId, email, role, registeredAt` | Eventual (< 2 sec) | Outbox retry with DLQ. Consumer creates blank default `UserProfile` if absent. | `eventId` |
| **WF-02** | User Registration Welcome Email | `hyrrapp-identity-service` | `hyrrapp-notification-service` | `EVT-IAM-001` (`user.registered`) | **Async (Kafka)** | `userId, email, verificationToken` | Eventual (< 5 sec) | Outbox retry; consumer sends SMTP email. | `eventId` |
| **WF-03** | Company Creation & Billing Bootstrap | `hyrrapp-company-service` | `hyrrapp-billing-service` | `EVT-CMP-001` (`company.created`) | **Async (Kafka)** | `companyId, ownerUserId, legalName` | Eventual (< 1 sec) | Outbox retry; billing creates free-tier subscription ledger. | `companyId` |
| **WF-04** | Job Creation Quota Verification | `hyrrapp-job-service` | `hyrrapp-billing-service` | `API-INTL-BIL-001` (`/quotas/jobs/check-and-reserve`) | **Sync (REST)** | `companyId, requestedSlots: 1` | Immediate Strong Consistency | Timeout: 1000ms. Fallback: Save job as `DRAFT`, block `PUBLISHED` transition. | `Idempotency-Key` |
| **WF-05** | Job Publication Catalog Propagation | `hyrrapp-job-service` | `hyrrapp-search-service` | `EVT-JOB-002` (`job.published`) | **Async (Kafka)** | Full job index payload (title, skills, salary, location) | Eventual (< 2 sec) | Kafka retry; search service updates Elasticsearch index. | `jobId + eventVersion` |
| **WF-06** | Job Publication Recommendation Matrix | `hyrrapp-job-service` | `hyrrapp-recommendation-service` | `EVT-JOB-002` (`job.published`) | **Async (Kafka)** | `jobId, skillRequirements, experienceYears` | Eventual (< 30 sec) | Outbox retry; recalculates candidate-job vector match score. | `jobId` |
| **WF-07** | Job Form Schema Fetch on Apply | `hyrrapp-application-service` | `hyrrapp-job-service` | `API-INTL-JOB-001` (`/form-schema`) | **Sync (REST)** | `jobId` | Strong Read Consistency | Timeout: 800ms. Fallback: Serve from Redis cache (`TTL=24h`). | N/A (GET) |
| **WF-08** | Dynamic Form Server Validation | `hyrrapp-application-service` | `hyrrapp-job-service` | `API-INTL-JOB-002` (`/form-schema/validate`) | **Sync (REST)** | `jobId, formVersionId, answersMap` | Immediate Server Validation | Timeout: 1000ms. Fallback: Reject with HTTP 503 "Validation service unavailable, please retry". | Request payload hash |
| **WF-09** | Application Submitted Pipeline Alert | `hyrrapp-application-service` | `hyrrapp-notification-service` | `EVT-APP-001` (`application.submitted`) | **Async (Kafka)** | `applicationId, jobId, companyId, candidateUserId` | Eventual (< 3 sec) | Outbox retry; notification service dispatches email to candidate & recruiter. | `applicationId` |
| **WF-10** | Application Status Change Progression | `hyrrapp-application-service` | `hyrrapp-interview-service` | `EVT-APP-002` (`application.stage.changed`) | **Async (Kafka)** | `applicationId, newStage: 'INTERVIEWING'` | Eventual (< 1 sec) | Outbox retry; interview service unlocks scheduling for candidate. | `applicationId + stage` |
| **WF-11** | Interview Application Pre-Condition | `hyrrapp-interview-service` | `hyrrapp-application-service` | `API-INTL-APP-001` (`/applications/{id}/summary`) | **Sync (REST)** | `applicationId` | Strong Read Consistency | Timeout: 500ms. If application missing or withdrawn, reject scheduling with HTTP 400. | N/A (GET) |
| **WF-12** | Interview Scheduled Invites & Calendar | `hyrrapp-interview-service` | `hyrrapp-notification-service` | `EVT-INT-001` (`interview.scheduled`) | **Async (Kafka)** | `interviewId, scheduledAt, candidateEmail, interviewerEmails` | Eventual (< 5 sec) | Outbox retry; dispatches iCalendar / Google Meet invitations. | `interviewId` |
| **WF-13** | Company Member Invitation Validation | `hyrrapp-company-service` | `hyrrapp-identity-service` | `API-INTL-IAM-001` (`/users/{id}/status`) | **Sync (REST)** | `userId` | Immediate Strong Consistency | Timeout: 500ms. Fallback: Fail fast if user does not exist. | N/A (GET) |
| **WF-14** | Distributed Audit Event Logging | All Services | `hyrrapp-governance-service` | `EVT-GOV-001` (`governance.audit.recorded`) | **Async (Kafka)** | `actorUserId, action, entityType, entityId, timestamp` | Eventual (< 10 sec) | Asynchronous buffer / background flush; zero impact on user response latency. | `eventId` |

---

## 3. Resilience & Circuit Breaker Invariants

To avoid cascading failures across synchronous inter-service chains:
1. **Circuit Breaker Threshold:** All OpenFeign clients use Resilience4j with a sliding window of 20 calls, opening the circuit if failure rate exceeds 50%.
2. **Circuit Half-Open State:** Re-tests provider service with 5 probe requests after a 10-second wait duration.
3. **Bulkheading:** Dedicated thread pools allocated per remote service (maximum 20 concurrent threads per downstream target) to prevent thread exhaustion.
4. **Zero Cascading Blocking:** Synchronous calls never exceed a total of 1 remote hop in a user request cycle (Service A -> Service B, never Service A -> Service B -> Service C).
