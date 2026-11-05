# Module 15 — Tenant Routing, Isolation, and Privacy Safeguards

## 1. Multi-Tenant Index Routing
HirrApp is an enterprise recruitment platform serving multiple tenant organizations. Ingestion workers must guarantee that events for Tenant A never write to, modify, or leak into Tenant B's search index.

---

## 2. Tenant Safety Invariants

### 2.1 Trusted Tenant Identity
* `tenantId` is strictly extracted from the event header `X-Tenant-ID` or authoritative event contract field `tenantId` (derived from PostgreSQL `JobPosting.getCompanyId()`).
* Client-supplied HTTP parameters or unverified message payload overrides are explicitly ignored.

### 2.2 Governed Index Resolution via `CanonicalIndexRegistry`
* The target index is **NEVER** constructed by concatenating arbitrary user strings.
* The destination write alias is resolved strictly through [`CanonicalIndexRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/index/multitenant/CanonicalIndexRegistry.java):
  ```java
  IndexFamily indexFamily = resolveIndexFamily(aggregateType);
  String targetWriteAlias = indexFamily.getWriteAlias(); // e.g., "hyrrapp_jobs_active"
  ```

### 2.3 Shared Index Multi-Tenant Filtering
* In shared indices (`hyrrapp_jobs_*`, `hyrrapp_candidates_*`), every `SearchDocumentEnvelope` explicitly embeds:
  * `companyId`: The verified numeric tenant ID.
  * `visibility`: `PUBLIC`, `INTERNAL`, or `CONFIDENTIAL`.
* This ensures that later search queries (Module 18+) can apply mandatory Elasticsearch/OpenSearch term filters:
  ```json
  { "term": { "companyId": 1001 } }
  ```

---

## 3. Privacy and Content Eligibility

### 3.1 Non-Searchable Status Removal
If an entity transitions to an ineligible state:
* `ARCHIVED`, `DRAFT`, `DELETED`, or `WITHDRAWN`
* `SearchIngestionWorker` automatically executes `executeOpenSearchDelete(targetWriteAlias, docId)`.
* This guarantees that unapproved drafts or archived historical positions do not appear in active search results.

### 3.2 Confidential Data Exclusions
* Passwords, session tokens, recruiter compensation notes, and candidate private contact data are never included in `SearchDocumentEnvelope` content or attributes.
* If a payload contains restricted keys, the worker rejects the message.

