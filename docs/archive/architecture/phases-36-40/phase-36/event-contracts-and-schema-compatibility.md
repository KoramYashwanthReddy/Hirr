# Module 36 — Event Contracts & Schema Compatibility

## 1. Overview

Event schema drift across independently evolved microservices is a primary cause of poison messages. Module 36 formalizes event contracts, versioning semantics, and forward/backward schema compatibility rules.

---

## 2. Event Envelope Structure

All asynchronous domain events adhere to a CloudEvents-compatible `EventEnvelope` format:

```json
{
  "specversion": "1.0",
  "id": "evt-77a8b3c1-92df-423c-a5b6-72d80d2ff13e",
  "source": "com.hyrrapp.recruitment.applications",
  "type": "APPLICATION_STAGE_CHANGED",
  "time": "2026-10-31T19:40:00Z",
  "datacontenttype": "application/json",
  "dataschema": "urn:hyrrapp:events:application_stage_changed:v1",
  "tenantid": "tenant_enterprise_01",
  "correlationid": "corr-4f1e98a2",
  "causationid": "caus-10a9f82d",
  "data": {
    "applicationId": 1042,
    "jobId": 305,
    "candidateId": 8901,
    "fromStage": "APPLIED",
    "toStage": "TECHNICAL_INTERVIEW",
    "updatedBy": "recruiter@acmecorp.com"
  }
}
```

---

## 3. Schema Compatibility Guidelines

1. **Additive Changes (Backward Compatible)**:
   - Adding new optional fields to the `data` payload is permissible without incrementing the major `eventVersion`.
   - Older consumers ignore unrecognized JSON properties (Jackson configured with `FAIL_ON_UNKNOWN_PROPERTIES = false`).
2. **Breaking Changes (Major Version Increment)**:
   - Renaming or deleting mandatory properties requires incrementing `eventVersion` (e.g. from 1 to 2) and publishing to a versioned topic or distinct event type.
   - Dual-publishing is maintained during transition periods until all downstream consumers have migrated.
3. **Invalid Schema Handling**:
   - If a message fails JSON schema validation, it is immediately marked `PERMANENT_SCHEMA_VIOLATION` and routed to `dead_letter_messages` with zero retries.

