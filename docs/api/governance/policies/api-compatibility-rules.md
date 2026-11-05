# HirrApp API Compatibility Rules & Schema Evolution Guidelines

## 1. Core Principle: The Tolerant Reader Pattern

All API producers and consumers across HirrApp must adhere to the **Tolerant Reader Pattern** (Postel's Law: *"Be conservative in what you do, be liberal in what you accept from others"*).

1. **Service Producers**:
   - Must avoid breaking existing field semantics, removing documented fields, or tightening validations without a major version increment.
   - Must guarantee that older, un-migrated consumers can continue communicating with existing endpoints during rolling deployments.
2. **Consumers (Frontend & Integrations)**:
   - Must ignore unexpected or newly introduced JSON attributes rather than failing deserialization.
   - Frontend Vanilla JS clients must safely access nested properties using optional chaining (`item?.metadata?.score ?? 0`).
   - Java internal clients must configure Jackson with:
     ```java
     objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
     ```

---

## 2. Field-Level Compatibility Matrix

| Modification Type | Classification | Rule & Action Required |
|---|---|---|
| **Add optional request parameter** | Compatible | Permitted in minor releases. Must specify a safe default value on the server. |
| **Add mandatory request parameter** | **BREAKING** | Forbidden in active version. Must create new major version (`v2`) or provide default. |
| **Add new response field** | Compatible | Permitted. Client models must ignore unknown attributes. |
| **Remove response field** | **BREAKING** | Forbidden. Field must be marked `@Deprecated`, set to null or dummy value, and maintained until sunset. |
| **Rename field** | **BREAKING** | Forbidden. The old field name must be preserved alongside the new field (dual-emission) until the major version is retired. |
| **Change field data type** | **BREAKING** | Forbidden. e.g., Integer to String, or Boolean to Enum. Requires new major version. |
| **Add new enum value** | Conditionally Compatible | Allowed if consumers support fallback/unknown parsing, or in open-ended statuses. Otherwise requires major version. |
| **Remove enum value** | **BREAKING** | Forbidden. Server must still parse the legacy value and translate internally. |
| **Tighten validation rule** | **BREAKING** | Forbidden. e.g., shortening max string length or restricting regex format. |
| **Relax validation rule** | Compatible | Permitted. Allowing a broader character set or larger number range is backward-compatible. |
| **Alter HTTP Status Code** | **BREAKING** | Forbidden. Changing `200 OK` to `204 No Content` or `201 Created` to `200 OK` breaks clients inspecting exact statuses. |

---

## 3. Request & Response Contract Conventions

### 3.1 Standard Response Envelopes
Where endpoints return standardized wrappers:
```json
{
  "success": true,
  "data": { ... },
  "message": "Operation successful",
  "timestamp": "2026-10-25T14:30:00Z"
}
```
* The root keys (`success`, `data`, `message`, `timestamp`) are immutable. No service may remove or rename these keys.
* When pagination is applied, the response must embed standard Spring Data `Page` metadata (`content`, `totalElements`, `totalPages`, `size`, `number`, `first`, `last`).

### 3.2 Error Response Format (RFC 7807)
All error responses across all versions and services must adhere to the standardized structure:
```json
{
  "type": "https://hyrrapp.com/errors/invalid-request",
  "title": "Bad Request",
  "status": 400,
  "detail": "Field 'title' must not be blank",
  "instance": "/api/v1/jobs",
  "code": "ERR_VALIDATION_FAILED",
  "timestamp": "2026-10-25T14:30:00Z",
  "fieldErrors": [
    {
      "field": "title",
      "message": "must not be blank",
      "rejectedValue": ""
    }
  ]
}
```
* **Security Redaction**: Under no circumstances may an error payload expose Java stack traces, database schema details, SQL queries, or internal container hostnames.

---

## 4. Asynchronous Event Schema Evolution (Kafka / Outbox)

HirrApp uses domain events for eventual consistency across domain modules. Event schemas are governed by the following rules:

1. **Event Envelope Invariant**:
   Every domain event must include standard metadata:
   ```json
   {
     "eventId": "a7b3c2d1-0000-4000-8000-000000000000",
     "eventType": "JOB_POSTED",
     "aggregateType": "JOB",
     "aggregateId": "1001",
     "schemaVersion": "1.0.0",
     "occurredAt": "2026-10-25T14:30:00Z",
     "payload": { ... }
   }
   ```
2. **Payload Additions**:
   - New payload fields may be added with default values.
   - Existing subscribers must ignore unrecognized JSON properties.
3. **Breaking Schema Changes**:
   - If an event payload fundamentally changes its structure, the `eventType` or `schemaVersion` must be incremented (e.g., `JOB_POSTED_V2`).
   - The publisher must dual-publish both `v1` and `v2` events during the consumer migration grace period.

---

## 5. Frontend Compatibility Safeguards

1. **Centralized HTTP Client**:
   All Vanilla JavaScript client scripts must interact with backend APIs exclusively through `/static/js/api/http-client.js`.
2. **Deprecation Header Detection**:
   `http-client.js` transparently inspects response headers:
   - On detecting `Deprecation: true`, it logs a warning in developer console:
     `[API Deprecation Warning] Endpoint /api/jobs is deprecated. Migration required.`
   - Dispatches a custom browser event `api:deprecated` with sunset date and successor URL for monitoring.
3. **Fail-Safe Fallbacks**:
   When receiving HTTP 410 Gone on retired endpoints, the client must display an informative user message prompting page refresh or redirection, avoiding blank UI screens.
