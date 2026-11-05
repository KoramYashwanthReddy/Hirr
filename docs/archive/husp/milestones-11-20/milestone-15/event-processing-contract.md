# Module 15 — Event Processing Contract and Validation Rules

## 1. Event Input Contract
The ingestion worker strictly adheres to the canonical `SearchOutboxEventContract` established in Modules 13 and 14.

### Supported Fields
```json
{
  "eventId": "f7842b08-8e8e-49b2-938a-02dca007a83a",
  "aggregateId": "42",
  "aggregateType": "JOB_POSTING",
  "aggregateVersion": 2,
  "action": "STATUS_CHANGED",
  "tenantId": "1001",
  "occurredAt": "2026-11-01T21:45:00.000Z",
  "status": "PENDING",
  "correlationId": "req-9912048",
  "payload": {
    "title": "Principal Java Architect",
    "department": "Engineering",
    "employmentType": "FULL_TIME",
    "status": "ACTIVE",
    "version": 2
  }
}
```

---

## 2. Ingestion Validation Pipeline

Before touching OpenSearch or the database, `SearchIngestionWorker` performs multi-step structural validation:

1. **JSON Object Integrity**:
   * Ensures the message value is non-null and parses to a JSON Object node.
   * If parsing fails: immediately quarantined to DLT (`MalformedJson`).
2. **Metadata Presence**:
   * Inspects both Kafka record headers and JSON root fields:
     * `X-Event-ID` / `eventId` (Must be non-empty String)
     * `X-Tenant-ID` / `tenantId` (Must be positive numeric Long)
     * `X-Aggregate-Type` / `aggregateType` (Must map to supported `SearchEntityType`)
     * `X-Aggregate-ID` / `aggregateId` (Must be positive numeric Long)
     * `action` (Must match `SearchOutboxAction`)
3. **Payload Sanitization Enforcement**:
   * Any prohibited keys present in payload (`password`, `jwt`, `token`, `secret`, `credential`) are rejected.

---

## 3. Supported Entity Types and Domain Routing

| Aggregate Type | Search Entity Type | Target Index Family | OpenSearch Write Alias |
| :--- | :--- | :--- | :--- |
| `JOB`, `JOB_POSTING`, `JOB_REQUISITION` | `SearchEntityType.JOB` | `IndexFamily.JOB` | `hyrrapp_jobs_active` |
| `CANDIDATE`, `PEOPLE`, `APPLICANT` | `SearchEntityType.CANDIDATE` | `IndexFamily.CANDIDATE` | `hyrrapp_candidates_active` |
| `COMPANY`, `ORGANIZATION` | `SearchEntityType.COMPANY` | `IndexFamily.COMPANY` | `hyrrapp_companies_active` |
| `RECRUITMENT_CONTENT`, `CONTENT`, `DOCUMENT` | `SearchEntityType.DOCUMENT` | `IndexFamily.DOCUMENT` | `hyrrapp_content_active` |

Any event carrying an unrecognized aggregate type is categorized as invalid and forwarded to DLT.

