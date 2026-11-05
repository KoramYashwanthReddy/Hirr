# Module 33: Notification Automation Event Trigger Model & Idempotency Specification

## 1. Supported Event Types and Envelope Formats

The automation engine evaluates two styles of inbound messages:
1. **Canonical Event Envelopes**: Typed cross-service events wrapped with standardized metadata (`eventId`, `eventType`, `tenantId`, `correlationId`, `timestamp`, `payload`).
2. **Domain Events**: Internal hiring, recruitment, application, interview, and subscription domain events passed via `NotificationDomainEventConsumer`.

### Event Mapping Reference

| Event Key | Trigger Category | Primary Payload Attributes | Typical Automation Actions |
|---|---|---|---|
| `APPLICATION_SUBMITTED` | `RECRUITMENT_APPLICATION_EVENT` | `candidateId`, `jobId`, `department`, `stage` | Send confirmation email to candidate, notify hiring manager |
| `APPLICATION_SHORTLISTED` | `RECRUITMENT_APPLICATION_EVENT` | `candidateId`, `jobId`, `candidateName` | Dispatch recruiter alert, schedule initial screening reminder |
| `INTERVIEW_SCHEDULED` | `INTERVIEW_EVENT` | `interviewId`, `candidateId`, `interviewerId`, `scheduledTime`, `interviewType` | Send calendar invites, schedule 24h candidate reminder |
| `INTERVIEW_CANCELLED` | `INTERVIEW_EVENT` | `interviewId`, `reason`, `cancelledBy` | Trigger immediate alert to participants, cancel scheduled reminders |
| `SUBSCRIPTION_UPGRADED` | `SUBSCRIPTION_EVENT` | `tenantId`, `newPlan`, `quotaGranted` | Send admin celebratory email, unlock priority channels |
| `SUBSCRIPTION_QUOTA_LOW` | `SUBSCRIPTION_EVENT` | `tenantId`, `currentUsage`, `limit`, `percentUsed` | Send warning notification to billing owner |
| `NOTIFICATION_FAILED` | `NOTIFICATION_LIFECYCLE_EVENT` | `notificationId`, `channel`, `errorClassification` | Trigger administrative failover or developer alert |

---

## 2. Event Ingestion Pipeline & Hook Placement

Event processing is integrated directly into `NotificationDomainEventConsumer`:

```java
// Inside handleDomainEvent(Map<String, Object> event)
if (automationEngineProvider != null && automationEngineProvider.getIfAvailable() != null) {
    try {
        automationEngineProvider.getIfAvailable().processEvent(
                eventType,
                tenantId,
                payload,
                eventId,
                correlationId
        );
    } catch (Exception e) {
        log.error("NotificationAutomationEngine failed to process event [{}]: {}", eventId, e.getMessage(), e);
    }
}
```

This ensures that automation evaluation occurs **transactionally and safely** within the message consumption boundary, without breaking primary consumer processing.

---

## 3. Idempotency & Deduplication Guarantees

In distributed microservice environments, message redelivery is guaranteed by network retries, at-least-once message brokers, and transactional outbox replays. Duplicate trigger execution could result in duplicate emails or multiple reminder bookings.

### Deduplication Key Construction

The automation engine builds an explicit, compound deduplication key:

$$\text{deduplicationKey} = \text{"exec-" } + \text{ruleKey} + \text{"-v"} + \text{ruleVersion} + \text{"-"} + \text{eventId}$$

Example: `exec-candidate-shortlist-v1-evt-98234-a8f`

### Execution Semantics

```mermaid
flowchart TD
    EV[Inbound Event Ingested] --> K[Compute Deduplication Key]
    K --> Q{Execution Key Exists in DB?}
    Q -- Yes --> SKIP[Mark Duplicate - Log INFO - Skip Action Execution]
    Q -- No --> COND{Evaluate Declarative Conditions}
    COND -- False --> LOG_SKIP[Save Execution Record as SKIPPED]
    COND -- True --> DISP[Execute Actions & Dispatch Notification]
    DISP --> SAVE[Save Execution Record as COMPLETED]
```

1. **Rule Version Scoping**: By incorporating `rule.getVersion()` into the key, updating a rule to version `v2` permits re-evaluation if a subsequent domain event of the same type occurs, while strictly protecting against redeliveries of the identical event for that specific rule version.
2. **Database Constraint Enforcement**: The column `deduplication_key` on table `notification_automation_executions` enforces a `UNIQUE` constraint, guaranteeing concurrency safety across clustered service instances.

