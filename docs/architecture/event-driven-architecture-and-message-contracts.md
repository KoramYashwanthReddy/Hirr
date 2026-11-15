# Event-Driven Architecture, Message Broker & Event Contract Governance

## 1. Executive Summary

This architecture document formally specifies the Event-Driven Architecture (EDA), transport selection rationale, event contract standards, and message envelope governance for the HirrApp recruitment and enterprise support platform.

In alignment with **ADR-0001 (Modular Monolith Baseline)** and **ADR-0002 (In-Process Domain Event Bus)**:
1. **In-Process Enterprise Event Bus Baseline:** HirrApp utilizes an in-process, asynchronous domain event bus (`EnterpriseEventBus`) backed by worker thread pools, transaction synchronizations, and an in-memory Dead-Letter Queue (poison-message quarantine registry). Operating an external message broker (Kafka or RabbitMQ) for modular monolith components is rejected due to unnecessary infrastructure maintenance, operational complexity, and network serialization costs.
2. **CloudEvents-Aligned Canonical Envelope:** All domain and integration events are wrapped in a standardized envelope (`EventEnvelope<T>`). This structure guarantees the end-to-end propagation of distributed trace identifiers (`correlationId`, `causationId`), semantic schema versioning (`eventVersion`), and verified company tenancy (`tenantId`).
3. **Decoupled Event Payloads:** Payloads are bound to explicit event DTOs. Direct serialization of JPA persistence entities is strictly forbidden across event boundaries.

---

## 2. Event Envelope Standard

All published events adhere to the CloudEvents-inspired `EventEnvelope<T>` standard:

```json
{
  "eventId": "3c90e38a-3647-497b-bb6f-87a36cb077d7",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-11-13T12:00:00Z",
  "producer": "hyrrapp-job-service",
  "correlationId": "4a7f29b1-e283-49d7-8321-72901c1284a0",
  "causationId": "cmd-pub-9921",
  "tenantId": "tenant-enterprise-42",
  "payload": {
    "jobId": 1042,
    "title": "Staff Backend Engineer",
    "companyId": 42,
    "recruiterId": 7,
    "department": "Platform Engineering",
    "publishedAt": "2026-11-13T12:00:00Z"
  }
}
```

---

## 3. Authoritative Event Catalog

| Event Code | Event Type | Owning Domain | Producer | Primary Consumers | Lifecycle Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `EVT-JOB-002` | `job.published` | Job Domain | `hyrrapp-job-service` | Applications, Notifications, Billing | `IMPLEMENTED` |
| `EVT-APP-001` | `application.submitted` | Application Domain | `hyrrapp-application-service` | Notifications, Recruiter Inbox, Support | `IMPLEMENTED` |
| `EVT-APP-002` | `application.stage.changed` | Application Domain | `hyrrapp-application-service` | Notifications, Candidate Portal, Analytics | `IMPLEMENTED` |
| `EVT-BILL-001` | `billing.subscription.activated` | Billing Domain | `hyrrapp-billing-service` | Company Management, Notifications | `IMPLEMENTED` |
| `EVT-AUTH-001` | `user.registered` | Identity Domain | `hyrrapp-auth-service` | Notifications, Candidate Onboarding | `IMPLEMENTED` |
| `EVT-INTV-001` | `interview.scheduled` | Interview Domain | `hyrrapp-interview-service` | Notifications, Calendar Sync | `IMPLEMENTED` |
| `EVT-NOTIF-001` | `notification.dispatched` | Notification Domain | `hyrrapp-notification-service`| Security Audit Log | `IMPLEMENTED` |
| `EVT-SUPP-001` | `support.ticket.created` | Support Domain | `hyrrapp-support-service` | Notifications, Support AI Copilot | `PLANNED` |
| `EVT-SUPP-002` | `support.ticket.resolved` | Support Domain | `hyrrapp-support-service` | Notifications, Audit Log | `PLANNED` |

---

## 4. Delivery Semantics & Failure Resilience

1. **At-Least-Once Asynchronous Delivery:**
   - Event publication occurs post-transaction commit via Spring's `TransactionSynchronizationManager`.
   - Consumers process messages asynchronously without blocking parent HTTP execution threads.
2. **Idempotency Boundary:**
   - Consumers use `eventId` (UUIDv4) as a deduplication token. Operations that alter database state must verify that the `eventId` has not been processed.
   - *Note:* Full distributed transactional outbox and durable database deduplication are reserved for **Module 15**.
3. **Poison Message Quarantine (Dead-Letter Registry):**
   - Transient failures trigger bounded exponential retries (up to 3 attempts with randomized jitter).
   - Repeatedly failing events are moved to `EventQuarantineRegistry` to prevent unhandled exceptions from exhausting worker threads.

---

## 5. Security & Multi-Tenancy Invariants

1. **Tenant Context Propagation & Sanitization:**
   - `TenantContextHolder` context is extracted from the publisher and attached to the `EventEnvelope.tenantId`.
   - The consuming worker thread binds the tenant context for processing and guarantees cleanup in a `finally` block.
2. **Data Minimization:**
   - Sensitive credentials, raw passwords, authentication tokens (JWTs), and full payment-card numbers must **never** be included in event payloads. Stable identifiers and internal references are used instead.

---

## 6. Verification & Governance

All event contracts are cataloged in [event-contract-inventory.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/event-contract-inventory.json) and inspected via the **HirrApp Event Contract Governance Center** frontend dashboard.

