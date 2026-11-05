# Module 13: Canonical Outbox Event Contract

## 1. Overview
The Canonical Outbox Event Contract defines the standardized schema for search-relevant business mutation events. The contract aligns with CloudEvents and the existing `EventEnvelope` conventions in `hyrrapp-common`.

## 2. Event Contract Specification (`SearchOutboxEventContract`)

```
┌────────────────────────────────────────────────────────┐
│ SearchOutboxEventContract (Version 1)                   │
├────────────────────────────────────────────────────────┤
│ eventId:            UUIDv4 (Stable, unique)            │
│ eventType:          e.g. "hirrapp.search.job.v1"       │
│ schemaVersion:      1 (Starting baseline)              │
│ aggregateType:      "JOB" | "CANDIDATE" | "COMPANY"    │
│ aggregateId:        Authoritative Entity ID (String)   │
│ tenantId:           Scalar Company/Organization ID     │
│ action:             CREATED | UPDATED | STATUS_CHANGED │
│                     | VISIBILITY_CHANGED | DELETED     │
│ aggregateVersion:   Source Optimistic Lock Version     │
│ occurredAt:         Instant (UTC)                      │
│ correlationId:      W3C / HTTP Request Correlation ID  │
│ causationId:        Triggering Command Identifier      │
│ payload:            SearchOutboxPayload (Minimized)    │
│ status:             PENDING                            │
└────────────────────────────────────────────────────────┘
```

## 3. Payload Minimization Specification (`SearchOutboxPayload`)
The event payload contains only the reference fields necessary for downstream search projection updates:
* `aggregateId`: Primary key string.
* `aggregateType`: Domain entity type.
* `tenantId`: Owning company/organization ID.
* `title`: Display title.
* `status`: Business lifecycle status.
* `isPublic`: Public discovery boolean.
* `visibility`: `PUBLIC` | `COMPANY_INTERNAL` | `CONFIDENTIAL` | `DELETED`.
* `searchAttributes`: Map of filterable/searchable attributes (e.g. `department`, `location`, `employmentType`, `workplaceType`, `skillsRequired`, `salaryMin`, `salaryMax`).

### Prohibited Payload Content:
* No candidate resumes, cover letters, or free-form notes.
* No passwords, hashes, API keys, or JWT tokens.
* No internal auth headers, recruiter private notes, or candidate PII (phone, SSN, home address).
* Automated validation (`SearchOutboxPayload.validateAttributeKey`) rejects keys containing `password`, `secret`, `token`, `key`, or `auth`.

## 4. Contract Schema Evolution Rules
* Backward-compatible additive changes are permitted in minor revisions.
* Breaking structural changes require incrementing `schemaVersion` (e.g., from `1` to `2`) and publishing under a new event type (e.g. `hirrapp.search.job.v2`).

