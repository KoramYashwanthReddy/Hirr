# Module 11 — Event Integration & Notification Event Catalog

## 1. Overview & Event-Driven Topology

In accordance with Module 09's canonical event contracts, the Notification Service consumes domain events published across HirrApp's microservices and transforms them into notification commands.

```mermaid
sequenceDiagram
    autonumber
    participant JobService as hyrrapp-jobs-service
    participant AppService as hyrrapp-applications-service
    participant EventBus as Event Bus / Apache Kafka
    participant NotifConsumer as NotificationDomainEventConsumer
    participant NotifService as NotificationService
    participant LifecycleMgr as NotificationLifecycleManager
    participant DB as PostgreSQL (notifications)

    AppService->>EventBus: Publish EventEnvelope(type="APPLICATION_STATUS_CHANGED", eventId="evt-101")
    EventBus->>NotifConsumer: Deliver EventEnvelope<Map<String, Object>>
    Note over NotifConsumer: 1. Validate EventEnvelope schema<br/>2. Extract correlationId, tenantId, causationId<br/>3. Resolve recipient userId / email<br/>4. Generate idempotencyKey = "notif-envelope-evt-101"
    NotifConsumer->>NotifService: createNotification(command)
    Note over NotifService: 5. Check idempotency deduplication<br/>6. Check recipient notification preferences
    NotifService->>DB: Save Notification (status=ACCEPTED)
    NotifService->>LifecycleMgr: transition(PROCESSING)
    Note over NotifService: 7. Dispatch to In-App Inbox & Realtime STOMP<br/>8. Dispatch to Email (if enabled)
    NotifService->>LifecycleMgr: transition(COMPLETED)
    NotifService->>DB: Save Notification (status=COMPLETED)
```

---

## 2. Supported Domain Event Catalog

| Event Type | Producer Service | Schema Ver | Aggregate Type | Trigger Condition | Notification Category | Target Recipient |
| :--- | :--- | :---: | :--- | :--- | :--- | :--- |
| `application.submitted` | `hyrrapp-applications-service` | 1 | `APPLICATION` | Candidate submits job application | `APPLICATION_CREATED` | Candidate (`candidateId`/`userId`) |
| `application.stage_changed` | `hyrrapp-applications-service` | 1 | `APPLICATION` | Application moves to new review stage | `APPLICATION_STATUS_CHANGED` | Candidate (`userId`) |
| `interview.scheduled` | `hyrrapp-interview-service` | 1 | `INTERVIEW` | Interview round scheduled with candidate | `INTERVIEW_CREATED` | Candidate & Interviewer |
| `interview.rescheduled` | `hyrrapp-interview-service` | 1 | `INTERVIEW` | Time or participant changed | `INTERVIEW_RESCHEDULED` | Candidate & Interviewer |
| `interview.cancelled` | `hyrrapp-interview-service` | 1 | `INTERVIEW` | Interview session cancelled | `INTERVIEW_CANCELLED` | Candidate & Interviewer |
| `calendar.event_reminder` | `hyrrapp-monolith` / Worker | 1 | `CALENDAR_EVENT` | 15-minute advance reminder | `INTERVIEW_REMINDER` | Calendar Attendees |
| `company.verified` | `hyrrapp-company-service` | 1 | `COMPANY` | Company verification case approved | `COMPANY_APPROVED` | Employer Admin User |
| `company.suspended` | `hyrrapp-governance-service` | 1 | `COMPANY` | Company suspended due to compliance | `COMPANY_SUSPENDED` | Employer Admin User |
| `network.new_follower` | `hyrrapp-social-service` | 1 | `PROFILE` | User followed candidate/company | `NETWORK_NEW_FOLLOWER` | Followed User |

---

## 3. Canonical Event Envelope Contract Alignment

The consumer processes events adhering to Module 09's `com.hyrrapp.common.event.EventEnvelope`:

```json
{
  "eventId": "f7a3b4c1-8d2e-4f6a-9b1c-3e5f7a9b1c3e",
  "eventType": "APPLICATION_STATUS_CHANGED",
  "eventVersion": 1,
  "occurredAt": "2026-10-30T22:37:30.000Z",
  "producer": "hyrrapp-application-service",
  "tenantId": 3001,
  "aggregateType": "APPLICATION",
  "aggregateId": "888",
  "correlationId": "c-trace-envelope-11",
  "causationId": "cmd-hire-approve-99",
  "payload": {
    "userId": 2006,
    "email": "developer@example.com",
    "jobTitle": "Principal Engineer",
    "company": "HirrApp Cloud Corp",
    "status": "OFFER_EXTENDED"
  }
}
```

### 3.1 Recipient Resolution Strategy
1. The consumer inspects `payload.userId` or `payload.candidateId`.
2. If numeric ID is absent, it inspects `payload.email`, `payload.recipientEmail`, or `payload.userEmail`.
3. If neither user ID nor email can be resolved, the event is rejected with a structured warning: `Cannot resolve target recipient user from canonical event envelope`.

---

## 4. Idempotency & Duplicate Event Protection

### 4.1 Deduplication Key Algorithm
To prevent duplicate notifications when Kafka or EventBus re-delivers an event during consumer group rebalances or network retries, the consumer derives a deterministic idempotency key:
$$\text{IdempotencyKey} = \text{"notif-envelope-"} + \text{envelope.getEventId()}$$

### 4.2 Database Unique Constraint
PostgreSQL enforces uniqueness on `notifications.idempotency_key`:
- On the first attempt: The notification is created and saved.
- On duplicate redelivery: `notificationRepository.findByIdempotencyKey(key)` detects the pre-existing record and returns the cached entity without re-dispatching emails or in-app unread increments.

---

## 5. Failure Semantics & Known Limitations

1. **Crash Window**: As noted in Module 09, until Module 13 (Transactional Outbox) is implemented, there is a minor crash window between database commit and broker publication. The notification consumer's deterministic idempotency key guarantees that any re-delivered event is safely deduplicated.
2. **Malformed Payload Handling**: Unmapped event types or invalid payloads are discarded gracefully without crashing the consumer thread or failing the consumer group offset commit.

