# Module 09 — Event Contracts, Envelope Specification & Versioning Governance

## 1. Canonical Event Envelope Contract

All asynchronous messages across HirrApp microservices must be encapsulated in the standard **Canonical Event Envelope** ([`EventEnvelope.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/EventEnvelope.java)).

```json
{
  "eventId": "e89a32c2-8430-4b21-9e23-7fa345812901",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-10-30T12:00:00Z",
  "producer": "hyrrapp-job-service",
  "correlationId": "c-trace-9001",
  "causationId": "cmd-publish-101",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "tenantId": 42,
  "aggregateType": "JobPosting",
  "aggregateId": "101",
  "metadata": {
    "region": "us-east-1",
    "datacenter": "dc-1"
  },
  "payload": {
    "jobId": 101,
    "companyId": 42,
    "title": "Senior Cloud Architect",
    "employmentType": "FULL_TIME",
    "location": "Remote",
    "formVersionId": 1,
    "publishedAt": "2026-10-30T12:00:00Z"
  }
}
```

---

## 2. Envelope Fields Specification

| Field Name | Type | Presence | Description & Governance Invariant |
| :--- | :---: | :---: | :--- |
| **`eventId`** | `String` (UUIDv4) | **Required** | Globally unique message instance identifier. Stable across redeliveries; used for consumer idempotency deduplication. |
| **`eventType`** | `String` | **Required** | Canonical dot-separated event identifier (e.g. `job.published`, `application.submitted`). |
| **`eventVersion`**| `int` | **Required** | Major integer contract version (e.g. `1`, `2`). Aligned with schema major version. |
| **`occurredAt`** | `Instant` (ISO-8601 UTC) | **Required** | The exact UTC timestamp when the business fact occurred in the authoritative domain. |
| **`producer`** | `String` | **Required** | Approved identifier of the publishing service (e.g. `hyrrapp-job-service`). Defaulted to `hyrrapp-core` if omitted in monolith. |
| **`aggregateType`**| `String` | **Required** | The aggregate root domain entity name (e.g. `JobPosting`, `JobApplication`, `Company`). |
| **`aggregateId`** | `String` | **Required** | Identifier of the aggregate instance; serves as the Kafka message partition key. |
| **`correlationId`**| `String` | Optional | Propagated end-to-end request identifier connecting HTTP commands and downstream events. |
| **`causationId`** | `String` | Optional | Identifier of the immediate parent command or event that caused this event. |
| **`traceId`** | `String` | Optional | W3C distributed trace identifier (`traceparent`) for OpenTelemetry integration. |
| **`tenantId`** | `Long` | Conditional | Multi-tenant company identifier. Mandatory for all tenant-scoped business domains; null only for global platform events. |
| **`metadata`** | `Map<String, String>` | Optional | Non-sensitive runtime routing metadata (e.g. environment, region). Secrets strictly forbidden. |
| **`payload`** | `T` (Object) | **Required** | Strongly-typed domain payload conforming to the event schema. |

---

## 3. Schema Storage Location & Artifacts

Event contract definitions are maintained as version-controlled JSON Schemas in `services/hyrrapp-common`:
- [`contracts/schemas/events/job-published-v1.json`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/resources/contracts/schemas/events/job-published-v1.json)
- [`contracts/schemas/events/application-submitted-v1.json`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/resources/contracts/schemas/events/application-submitted-v1.json)
- [`contracts/schemas/events/interview-scheduled-v1.json`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/resources/contracts/schemas/events/interview-scheduled-v1.json)
- [`contracts/schemas/events/job-form-version-published-v1.json`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/resources/contracts/schemas/events/job-form-version-published-v1.json)
- [`contracts/schemas/events/user-registered-v1.json`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/resources/contracts/schemas/events/user-registered-v1.json)

Corresponding strongly typed Java payload classes reside in package `com.hyrrapp.common.event.catalog.payload.*` (and in `services/hyrrapp-common/src/main/java/com/hyrrapp/common/contract/event/payload/`).

---

## 4. Schema Versioning & Compatibility Rules

### 4.1 Compatibility Policy: `BACKWARD_ADDITIVE`
All domain events follow a strict **additive evolution** model:
1. **Adding an optional field**: Allowed without major version change. Consumers configure `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES = false` to safely ignore unrecognized new fields.
2. **Adding a required field**: Requires a new major schema version (e.g. `2.0.0`) or providing a default value.
3. **Removing a field**: Prohibited within a major version. Deprecated fields remain present with null/default values until the major version is retired.
4. **Renaming a field**: Prohibited. New fields must be added and old fields maintained in parallel.
5. **Changing a field's data type**: Prohibited within the same major version.

### 4.2 Breaking Change & Migration Procedure
When a breaking schema change is unavoidable:
1. Producer introduces a new event version (e.g., `eventVersion = 2`, schema `job-published-v2.json`, topic `hyrrapp.jobs.lifecycle.v2`).
2. Producer initiates a **Dual-Publishing Window**: Emits both v1 and v2 events for a designated transition period (minimum 14 days).
3. Downstream consumers migrate incrementally to consume v2.
4. Once all consumer groups have migrated (confirmed via Kafka consumer lag telemetry), producer sunsets v1 publishing.

