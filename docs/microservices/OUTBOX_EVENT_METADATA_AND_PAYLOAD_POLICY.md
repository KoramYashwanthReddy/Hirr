# OUTBOX EVENT METADATA & PAYLOAD POLICY

## Module 18: Data Contracts, Serialization & Privacy Rules

---

## 1. CloudEvents Metadata Standard

All events persisted in the transactional outbox must conform to the CloudEvents v1.0 standard representation encapsulated in `com.hyrrapp.common.event.EventEnvelope<T>`:

| Attribute | Specification | Purpose |
| :--- | :--- | :--- |
| `specversion` | `"1.0"` | CloudEvents standard specification version |
| `id` | UUID v4 (string) | Globally unique, idempotent message identifier |
| `source` | URI (e.g. `/hyrrapp/applications`) | Originating service context identifier |
| `type` | Dot-notation string | Logical event type (e.g. `job_application.submitted`) |
| `datacontenttype` | `"application/json"` | MIME type of serialized data payload |
| `time` | ISO-8601 UTC timestamp | Accurate business occurrence timestamp |
| `tenantId` | String / Long | Multi-tenant organization identifier |
| `correlationId`| UUID string | Request tracing correlation across services |
| `causationId` | UUID string | Identifies the trigger event for chained workflows |

---

## 2. Payload Serialization Rules

1. **DTOs Over Entities:** Event payloads MUST be constructed from explicit domain event DTOs (e.g., `JobApplicationSubmittedEventPayload`), NEVER directly from JPA entity instances. This prevents Hibernate lazy-loading exceptions, circular serialization errors, and accidental schema coupling.
2. **Deterministic Serialization:** Field ordering and null value omission (`@JsonInclude(Include.NON_NULL)`) should remain consistent to support hash verification and payload auditing.
3. **Payload Size Guard:** Event payloads must not exceed 1 MB (1,048,576 bytes). Payloads exceeding this limit must store large assets (e.g., resumes, videos) in S3/MinIO and include secure download URIs in the event payload.

---

## 3. Sensitive Data Restrictions (PII & Security)

To comply with GDPR, CCPA, and enterprise security standards:

* **Strictly Prohibited in Payloads:**
  - Plaintext passwords or password hashes.
  - API keys, JWT tokens, session cookies, OAuth secrets.
  - Credit card numbers, CVVs, or full bank account details.
  - Government identification numbers (SSN, National ID).
* **Permitted Candidate Information:**
  - Candidate ID (`candidateId`), sanitized name, work email.
  - Application metadata (`jobId`, `companyId`, `status`).
  - Immutable candidate form answers snapshot (`formVersionId`, `formAnswersJson`).\n