# SHARED EVENT CONTRACT CATALOG

## HirrApp Microservices Migration — Module 06

**Scope:** Asynchronous Kafka Domain Events & Schema Registry  
**Standard:** CloudEvents v1.0 Inspired Envelope (`EventEnvelope<T>`)  
**Schema Format:** JSON Schema Draft 2020-12  
**Status:** CANONICAL  

---

## 1. Event Infrastructure & Envelope Contract

Every asynchronous event transmitted over Apache Kafka adheres to the standard generic envelope `EventEnvelope<T>`:

```json
{
  "eventId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-10-24T12:00:00Z",
  "producer": "hyrrapp-job-service",
  "tenantId": 105,
  "correlationId": "corr-8f92-1234",
  "causationId": "cmd-pub-job-901",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "aggregateType": "JobPosting",
  "aggregateId": "1002",
  "metadata": {
    "environment": "production",
    "datacenter": "us-east-1"
  },
  "payload": { ... }
}
```

---

## 2. Event Contract Inventory

| Event Code | Event Type (`eventType`) | Target Kafka Topic | Producing Microservice | Consuming Microservices | Payload DTO Class | Bundled JSON Schema | Partition Key |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **EVT-JOB-001** | `job.published` | `hyrrapp.jobs.lifecycle.v1` | `hyrrapp-job-service` | Search, Recommendation, Notification, Billing | `JobPublishedEventPayload` | `job-published-v1.json` | `jobId` |
| **EVT-JOB-002** | `job.form.version.published` | `hyrrapp.jobs.forms.v1` | `hyrrapp-job-service` | Application Service, Search Indexer | `JobFormVersionPublishedEventPayload` | `job-form-version-published-v1.json` | `formId` |
| **EVT-APP-001** | `application.submitted` | `hyrrapp.application.pipeline.v1` | `hyrrapp-application-service` | Notification, Recruiter Pipeline, Analytics | `ApplicationSubmittedEventPayload` | `application-submitted-v1.json` | `applicationId` |
| **EVT-APP-002** | `application.stage.changed` | `hyrrapp.application.pipeline.v1` | `hyrrapp-application-service` | Notification, Interview Service, Candidate Timeline | `ApplicationStageChangedEventPayload` | Extends `application.submitted` | `applicationId` |
| **EVT-INT-001** | `interview.scheduled` | `hyrrapp.interviews.lifecycle.v1` | `hyrrapp-interview-service` | Notification, Calendar Sync, Candidate Timeline | `InterviewScheduledEventPayload` | `interview-scheduled-v1.json` | `interviewId` |
| **EVT-NOTIF-001**| `notification.dispatched`| `hyrrapp.notifications.events.v1` | `hyrrapp-notification-service`| Audit, User Activity Feed | `NotificationDispatchedEventPayload` | Extends Envelope | `notificationId` |
| **EVT-BILL-001**| `billing.payment.completed` | `hyrrapp.billing.events.v1` | `hyrrapp-billing-service` | Company Service, Entitlements Manager | `PaymentCompletedEventPayload` | Extends Envelope | `companyId` |
| **EVT-AUTH-001**| `user.registered` | `hyrrapp.identity.events.v1` | `hyrrapp-identity-service` | Profile Service, Notification Service | `UserRegisteredEventPayload` | `user-registered-v1.json` | `userId` |

---

## 3. Reliability & Idempotency Rules

1. **Transactional Outbox Mandate:** Producers never write to Kafka within a Spring JPA database transaction. Events are staged in local `outbox_events` tables in the same database transaction that commits the domain entity.
2. **Consumer Deduplication Mandate:** Consumers record incoming `eventId` values in a local `consumer_inbox` table. Replays of identical `eventId` are ignored idempotently, guaranteeing exactly-once business side effects.
