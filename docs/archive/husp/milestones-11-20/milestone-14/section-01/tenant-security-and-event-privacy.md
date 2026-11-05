# Module 14 — Tenant Security and Event Privacy Governance

## 1. Multi-Tenant Event Isolation
In a multi-tenant recruitment platform, candidate privacy, recruiter confidentiality, and company trade secrets must be strictly protected across all asynchronous message pipelines.

---

## 2. Security and Tenant Invariants

### 2.1 Preserving Authoritative Tenant Identity
* Every search event carries `tenantId` extracted directly from the authoritative business database record (e.g. `JobPosting.getCompanyId()`).
* Client-supplied HTTP headers or unvalidated parameters are NEVER used to populate event tenant identity.
* The trusted tenant identity is duplicated to Kafka header `X-Tenant-ID` and embedded in the partition key `<tenantId>:<aggregateId>`.

### 2.2 Payload Minimization (Zero Sensitive Field Exposure)
* Outbox and Kafka payloads contain only the bare minimum fields required for search index synchronization (e.g. `title`, `department`, `employmentType`, `status`, `version`).
* **Automated Rejection**: `SearchOutboxPayload` dynamically inspects all keys and rejects forbidden terms:
  * Prohibited substrings: `password`, `secret`, `jwt`, `token`, `credential`, `auth`, `api_key`.
* **PII Redaction**: Full candidate resumes, interview transcripts, internal recruiter notes, and salary negotiation histories are excluded from Kafka payloads. Downstream indexers hydrate only search-approved derived representations.

### 2.3 Sanitized Failure Logging
* When exceptions occur during Kafka publication:
  * Raw payloads and sensitive credentials are never dumped to the log file.
  * Only sanitized event identity (`eventId`), target topic, partition key, and error message summaries are logged (`log.error("Failed to publish outbox eventId={} to Kafka: {}", event.getEventId(), errorMsg)`).

### 2.4 Broker Authentication and Network Isolation
* In production, Kafka listeners are restricted to internal microservice virtual private networks (`hyrrapp-ms-net`).
* External public exposure of Kafka brokers is prohibited.
* Support for SASL_SSL / SCRAM-SHA-512 authentication is configured via Spring Kafka standard environment variables (`spring.kafka.properties.security.protocol`, `spring.kafka.properties.sasl.mechanism`).

