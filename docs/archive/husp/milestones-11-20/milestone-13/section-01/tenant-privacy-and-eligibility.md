# Module 13: Tenant Identity, Privacy, and Event Eligibility

## 1. Overview
The outbox subsystem guarantees tenant isolation, preserves entity privacy, and adheres to strict eligibility screening rules before recording search events.

## 2. Tenant Identity Rules
1. **Authoritative Source Binding**: Tenant identity (`tenantId`) is extracted directly from the authoritative business aggregate (`job.getCompanyId()`).
2. **Untrusted Client Headers**: The outbox service never accepts a client-supplied tenant ID override. Cross-tenant tampering is prevented at the service boundary.
3. **Multi-Tenant Partitioning**: In Module 14, Kafka messages will be partitioned using `tenantId` (or `{tenantId}:{aggregateId}`) to guarantee per-tenant in-order delivery.

## 3. Privacy Controls and PII Protection
The outbox payload includes only filterable and display metadata:
* **Allowed**: Job Title, Department, Location, Employment Type, Workplace Type, Experience Level, Required Skills, Salary Range, Currency, Publication Status.
* **Prohibited**: Recruiter personal notes, internal candidate assessment criteria, authorization tokens, passwords, session cookies, database credentials.
* **Key Validation**: Keys containing substrings `password`, `secret`, `token`, `key`, or `auth` are rejected by `SearchOutboxPayload.validateAttributeKey()`.

## 4. Search Eligibility Classification
Outbox records explicitly indicate whether a change affects public search or company-internal discovery:
* **Public Discovery**: `isPublic == true` and `status IN ('PUBLISHED', 'ACTIVE')` -> marked with `visibility = "PUBLIC"`.
* **Internal Discovery**: `isPublic == false` or `status IN ('DRAFT', 'PENDING_APPROVAL', 'PAUSED', 'CLOSED')` -> marked with `visibility = "COMPANY_INTERNAL"`.
* **Tombstone / Deletion**: Status transition to `ARCHIVED`, `DELETED`, or `WITHDRAWN` -> recorded with action `DELETED` and `visibility = "DELETED"`.

