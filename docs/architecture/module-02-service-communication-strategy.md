# Module 02: Inter-Service Communication & Resilience Strategy

## 1. Executive Summary

This document establishes the communication architecture and distributed resilience patterns for HirrApp. Grounded in the existing implementations within `services/hyrrapp-common`, this strategy defines when services interact synchronously via HTTP REST versus asynchronously via event streams, the transactional outbox architecture, idempotency guarantees, circuit breakers, and end-to-end telemetry propagation.

---

## 2. Core Communication Principles

1. **Synchronous REST: Strictly Bounded to Query-Response Operations**:
   - Used **only** when the calling service requires an immediate, blocking decision before proceeding (e.g. checking user credentials during login, pre-flight subscription quota validation prior to publishing a job).
   - Must never cascade across more than two service hops to avoid latency amplification and thread pool exhaustion.
2. **Asynchronous Events: Default for All State Changes**:
   - Used for all domain mutations where eventual consistency is acceptable (e.g. job publication notifications, search index updates, AI recommendation recalculations, audit logging).
   - Backed by a **Transactional Outbox** pattern ensuring that database state changes and event dispatches are committed atomically.
3. **Fail-Closed on Security, Fail-Open on Non-Critical Telemetry**:
   - Authentication and authorization failures immediately return HTTP 401/403.
   - Non-critical auxiliary failures (e.g. recommendation cache warming, search index latency) must never block the primary transaction.

---

## 3. Synchronous REST Communication Standards

### 3.1 Security & Cryptographic Contract
All internal service-to-service REST requests (`/internal/**`) must satisfy the verified cryptographic protocol implemented in `services/hyrrapp-common`:

```
Headers Required on Outbound Internal Calls:
├── X-Caller-Service:      Owning service name (e.g. "hyrrapp-jobs-service")
├── X-Internal-Timestamp:   Epoch millisecond timestamp (System.currentTimeMillis())
├── X-Internal-Signature:   Base64(HMAC-SHA256(secret, method + ":" + uri + ":" + timestamp + ":" + callerService))
├── X-Correlation-ID:       W3C / UUID request correlation trace token
└── X-Company-ID:           Current tenant ID (for multi-tenant data scoping)
```

- **Replay Protection**: The receiver rejects requests where `|currentTime - X-Internal-Timestamp| > 300,000 ms` (5 minutes) with HTTP 401 Unauthorized.
- **Constant-Time Verification**: Signature matching uses `MessageDigest.isEqual()` to prevent timing attacks.

### 3.2 Resilience & Fault Tolerance
All synchronous REST calls must be wrapped in `InternalRestClientFactory` with explicit Resilience4j policies:
- **Connection Timeout**: Maximum 5,000 ms.
- **Read Timeout**: Maximum 10,000 ms.
- **Circuit Breaker**: Open circuit after 50% failure rate over 20 calls; wait duration in open state: 10 seconds.
- **Fallback Behavior**: Graceful fallback returning default read-only degraded states or throwing `InternalServiceException` mapped to HTTP 502 Bad Gateway at the edge gateway.

---

## 4. Asynchronous Event-Driven Architecture

### 4.1 Canonical Event Envelope
All domain events published to Kafka must conform to the standard `EventEnvelope<T>` schema defined in `services/hyrrapp-common`:

```json
{
  "eventId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "eventType": "JOB_PUBLISHED",
  "eventVersion": "1.0",
  "timestamp": "2026-10-30T18:00:00.000Z",
  "sourceService": "hyrrapp-jobs-service",
  "tenantId": 1042,
  "correlationId": "corr-98234-abc",
  "causationId": "req-submit-job-55",
  "payload": {
    "jobId": 501,
    "companyId": 1042,
    "title": "Senior Staff Java Engineer",
    "locationType": "REMOTE",
    "publishedAt": "2026-10-30T18:00:00Z"
  }
}
```

### 4.2 Authoritative Domain Event Catalog

| Event Name | Owning Publishing Service | Kafka Topic | Consuming Services | Business Consequence |
|:---|:---|:---|:---|:---|
| `UserRegisteredEvent` | `hyrrapp-identity-service` | `hirr.identity.events` | `hyrrapp-profile-service`, `hyrrapp-notification-service` | Initializes candidate profile shell; dispatches welcome email. |
| `JobPublishedEvent` | `hyrrapp-jobs-service` | `hirr.jobs.events` | `hyrrapp-search-service`, `hyrrapp-recommendation-service`, `hyrrapp-notification-service` | Indexes job in Elasticsearch; computes candidate match scores; notifies matching talent. |
| `JobClosedEvent` | `hyrrapp-jobs-service` | `hirr.jobs.events` | `hyrrapp-search-service`, `hyrrapp-applications-service` | Removes job from search index; transitions active applications to archived. |
| `ApplicationSubmittedEvent` | `hyrrapp-applications-service` | `hirr.applications.events` | `hyrrapp-notification-service`, `hyrrapp-jobs-service` | Sends confirmation email to candidate; increments job application counter. |
| `StageChangedEvent` | `hyrrapp-applications-service` | `hirr.applications.events` | `hyrrapp-notification-service`, `hyrrapp-interview-service` | Triggers interview scheduling workflow when stage reaches `INTERVIEW`. |
| `OfferExtendedEvent` | `hyrrapp-applications-service` | `hirr.applications.events` | `hyrrapp-notification-service` | Delivers formal offer letter to candidate email and candidate portal. |
| `InterviewScheduledEvent` | `hyrrapp-interview-service` | `hirr.interview.events` | `hyrrapp-notification-service` | Dispatches calendar invites (ICS) to candidate and interviewers. |
| `PlanUpgradedEvent` | `hyrrapp-billing-service` | `hirr.billing.events` | `hyrrapp-jobs-service`, `hyrrapp-company-service` | Unlocks premium job posting quotas and advanced workspace features. |

---

## 5. Transactional Outbox and Idempotent Consumer Pattern

To guarantee **at-least-once delivery** without distributed 2-phase commits:

```
[ Business Service ]
       │
       ▼ (Single Local DB Transaction)
┌───────────────────────────────────────┐
│ 1. Mutate Domain Table (e.g. jobs)    │
│ 2. Insert Outbox Row (outbox_events)  │
└───────────────────────────────────────┘
       │
       ▼ (Asynchronous Background Poller)
[ Outbox Polling Relay / Debezium CDC ]
       │
       ▼ (Publish to Kafka Topic)
[ Apache Kafka KRaft Broker ]
       │
       ▼ (Consume Event)
[ Consumer Service ]
       │
       ▼ (Idempotency Check via consumer_inbox)
┌────────────────────────────────────────────────────────┐
│ If `eventId` exists in `consumer_inbox`:               │
│   --> ACK message immediately (Skip duplicate processing)
│ Else:                                                  │
│   --> Process business logic + Insert `eventId` to inbox
└────────────────────────────────────────────────────────┘
```

- **Idempotency Guard**: Both the publisher and subscriber use `consumer_inbox` tables with a unique constraint on `(event_id, consumer_group)`. Duplicate deliveries are safely acknowledged and discarded without re-executing business mutations.
- **Dead-Letter Queue (DLQ)**: If a consumer fails after 3 exponential backoff retries (1s, 2s, 4s with jitter), the message is routed to `hirr.dlq.<topic>` and registered in `quarantined_events` for manual inspection.

---

## 6. Distributed Consistency & Saga Orchestration

For business workflows spanning multiple services (e.g. **Company Onboarding**: create company -> provision billing subscription -> invite admin user):
- The system employs **Choreography-based Sagas** or **Orchestrated Sagas** via `DefaultSagaCoordinator.java`.
- Each step defines an explicit **Forward Action** and an **Idempotent Compensating Action**:
  - *Step 1*: Create company workspace (`hyrrapp-company-service`). *Compensation*: Mark workspace `DISABLED`.
  - *Step 2*: Provision Free plan (`hyrrapp-billing-service`). *Compensation*: Cancel subscription.
  - *Step 3*: Create Admin user account (`hyrrapp-identity-service`). *Compensation*: Suspend user.
- If Step 3 fails, the coordinator executes compensations in reverse order, ensuring eventual consistency without holding database row locks across network calls.

