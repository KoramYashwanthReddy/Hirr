# Domain Event Contracts & Architecture

## 1. Domain Event Catalog

The HirrApp platform publishes and consumes canonical domain events representing immutable business facts across its bounded contexts:

| Event Type | Aggregate Type | Producer Service | Description | Trigger |
|---|---|---|---|---|
| `company.registered` | `Company` | `hyrrapp-core` | New company entity registered | SuperAdmin or Company Owner registration |
| `company.verified` | `Company` | `hyrrapp-core` | Company verification stage completed | KYC / Verification workflow approval |
| `job.published` | `Job` | `hyrrapp-core` | Job posting created and published | Recruiter posts job vacancy |
| `job.updated` | `Job` | `hyrrapp-core` | Job posting details modified | Recruiter edits job posting |
| `job.closed` | `Job` | `hyrrapp-core` | Job posting archived or filled | Recruiter closes opening |
| `application.submitted` | `JobApplication` | `hyrrapp-core` | Candidate submits application | Candidate applies to job |
| `application.stage_changed` | `JobApplication` | `hyrrapp-core` | Application moves in recruitment pipeline | Recruiter screens or advances candidate |
| `interview.scheduled` | `Interview` | `hyrrapp-core` | Interview slot reserved and calendar invited | Recruiter schedules candidate interview |
| `billing.subscription.created` | `Subscription` | `hyrrapp-billing-service` | New company subscription activated | Plan purchase completed |
| `billing.subscription.canceled`| `Subscription` | `hyrrapp-billing-service` | Subscription scheduled for cancellation | Customer requests cancellation |
| `billing.invoice.paid` | `Invoice` | `hyrrapp-billing-service` | Inbound payment processed successfully | Gateway webhook confirmation |
| `notification.dispatch.requested`| `Notification` | `hyrrapp-core` | Email or SMS dispatch requested | System alert or user action |
| `notification.delivered` | `Notification` | `hyrrapp-notification-service` | Email/SMS delivered to provider | Provider delivery webhook confirmation |

---

## 2. Canonical CloudEvents Event Envelope

All domain and integration events transmitted across HirrApp microservices follow the canonical `EventEnvelope<T>` contract:

```json
{
  "eventId": "c8a411a7-19e5-4f76-9288-7f5be2462e21",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-10-23T14:30:00.000Z",
  "producer": "hyrrapp-core",
  "correlationId": "req-987654-abcd",
  "causationId": "cmd-job-publish-101",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "tenantId": 101,
  "aggregateType": "Job",
  "aggregateId": "505",
  "payload": {
    "jobId": 505,
    "title": "Principal Architect",
    "department": "Engineering",
    "status": "PUBLISHED"
  },
  "metadata": {
    "environment": "production",
    "datacenter": "ap-south-1"
  }
}
```

### 2.1 Envelope Field Requirements

| Field | Type | Mandatory | Description |
|---|---|---|---|
| `eventId` | String (UUIDv4) | Yes | Universally unique message identifier for deduplication. |
| `eventType` | String | Yes | Lowercase dot-separated event name (`{aggregate}.{past_tense_action}`). |
| `eventVersion` | int | Yes | Schema version integer, starting at 1. |
| `occurredAt` | ISO-8601 Instant | Yes | Exact UTC timestamp when the business fact occurred. |
| `producer` | String | Yes | Originating service name (`hyrrapp-billing-service`, `hyrrapp-core`). |
| `correlationId`| String | Yes | Distributed correlation ID propagated from HTTP context. |
| `causationId` | String | No | ID of the triggering command or parent event. |
| `traceId` | String | No | W3C traceparent or distributed trace identifier. |
| `tenantId` | Long | No | Tenant company ID for multi-tenant isolation; null if global. |
| `aggregateType`| String | No | Aggregate entity type name (`Job`, `Invoice`). |
| `aggregateId` | String | No | Identifier of the affected aggregate instance. |
| `payload` | Generic `T` / Map | Yes | Strongly-typed business event payload. |
| `metadata` | Map<String, String> | Yes | Extensible operational headers and routing context. |

---

## 3. Schema Versioning & Compatibility Rules

1. **Additive Evolution**:
   - Providers may add new optional fields to the `payload` or `metadata`.
   - Consumers configure `@JsonIgnoreProperties(ignoreUnknown = true)` to ensure unmodeled fields do not cause deserialization failures.
2. **Breaking Changes**:
   - Removing existing payload fields, changing data types, or altering the semantics of existing fields is classified as a breaking change.
   - Breaking changes require incrementing `eventVersion` or creating a new `eventType`.
3. **Consumer Safety**:
   - Consumers must reject events missing mandatory envelope fields (`eventId`, `eventType`, `occurredAt`).
   - Consumers must verify `tenantId` to prevent cross-tenant information leakage.

---

## 4. Transactional Consistency: Transactional Outbox Pattern

To prevent dual-write anomalies where a database transaction commits but the event notification is lost:

1. **Atomic Persistence**:
   - When business state changes, an outbox record containing the serialized `EventEnvelope<T>` is inserted within the **same local database transaction**.
2. **Asynchronous Publisher**:
   - A dedicated outbox poller fetches pending records in batches (`SELECT ... FOR UPDATE SKIP LOCKED` or monotonic status query).
   - Events are published to the target destination.
   - Upon successful publication, the outbox record is marked `PUBLISHED`.
3. **Recovery & Bounded Retry**:
   - If publication fails, exponential backoff is applied up to max retries (default: 5 attempts).
   - Poison messages that exceed retry limits are quarantined in the dead-letter registry for operator inspection.

---

## 5. Consumer Safety & Idempotent Processing

1. **At-Least-Once Delivery**: Events are delivered with at-least-once guarantees; consumers must be idempotent.
2. **Deduplication Guard**:
   - Consumers check incoming `eventId` against an idempotency ledger (`DefaultEventIdempotencyGuard` or database unique constraint).
   - Duplicate deliveries are acknowledged safely without executing side effects twice.
3. **Quarantine & Poison Message Handling**:
   - Malformed payloads or repeated runtime consumer exceptions route events to `DefaultEventQuarantineRegistry` to prevent consumer thread starvation.
