# HirrApp Unified Search Platform (HUSP) — Module 44
## Search Security Threat Assessment & Vulnerability Analysis

### 1. Threat Modeling Overview
Enterprise recruitment search systems process highly sensitive information, including candidate career histories, internal recruitment notes, compensation packages, company organizational structures, and confidential documents. This document details the threat model, attack vectors, and implemented defensive mitigations for HUSP Module 44.

```
+-------------------------------------------------------------------------------------------------------+
|                                        HUSP SEARCH THREAT MATRIX                                      |
+-------------------------------------------------------------------------------------------------------+
|  THREAT VECTOR                      | SEVERITY | IMPACT                     | MITIGATION MECHANISM    |
+-------------------------------------+----------+----------------------------+-------------------------+
|  1. Unauthorized Candidate Exposure | CRITICAL | Candidate PII leakage      | CandidateMapper allowlist|
|                                     |          | to competitors or public   | Role-gated domain access|
|  2. Cross-Tenant IDOR Infiltration  | CRITICAL | Competitor job & doc       | Server-derived tenantId |
|                                     |          | espionage                  | Strict filter override  |
|  3. Zombie Resurrection via Replay  | HIGH     | Deleted jobs/profiles      | Persistent Tombstones   |
|                                     |          | reappear in search results | Version barrier guards  |
|  4. Auxiliary PII Leak in Suggest   | HIGH     | Candidate email/phone      | SearchPrivacySanitizer  |
|                                     |          | leaked in popular query UI | PII aggregation blocker |
|  5. Incomplete GDPR Account Erasure | HIGH     | Regulatory fines, data     | Synchronous User Purge  |
|                                     |          | retention non-compliance   | Complete history delete |
|  6. Log & Error Credential Leakage  | MEDIUM   | Auth tokens / DB schema    | Sanitizer pattern mask  |
|                                     |          | exposed in log aggregators | Sanitized exception API |
+-------------------------------------------------------------------------------------------------------+
```

---

### 2. Detailed Threat Scenarios and Mitigations

#### Threat 1: Unauthorized Candidate and Personal Data Exposure
* **Vulnerability**: Direct query of candidate profiles or typeahead suggestions by unauthenticated users or candidates searching for peer profiles.
* **Attack Mechanism**: Attacker requests `/api/v1/search/candidates` or sends `POST /api/v1/search` with `entityTypes: ["candidate"]`.
* **Mitigation**:
  1. `SearchSecurityConfiguration`: `/api/v1/search/candidates` is gated with `@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")`.
  2. `UnifiedSearchRequestValidator`: Automatically detects `CANDIDATE` entity requests and validates calling principal entitlements via `SearchAuthorizationService.assertCanAccessCandidateDomain(principal)`.
  3. `CandidateSearchProjection` & `CandidateSearchDocumentMapper`: Only public and searchable profiles are indexed into OpenSearch. Sensitive fields (email, phone number, physical address, national ID, internal evaluations) are completely absent from search projections and search index representations.

#### Threat 2: Cross-Tenant Data Leakage via Client-Supplied Tenant Parameters
* **Vulnerability**: An authenticated recruiter of Company A attempts to supply `tenantId: 102` (belonging to Company B) to view internal requisitions or documents.
* **Attack Mechanism**: Insecure direct object reference (IDOR) via search request body (`tenantId`) or filter map (`companyId`).
* **Mitigation**:
  1. `UnifiedSearchRequestValidator.resolveAndValidateTenantContext()` extracts tenant context strictly from the authenticated JWT `SearchPrincipal.getCompanyId()`.
  2. Any client-supplied tenant identifier that diverges from the principal's company is rejected with `SearchRequestValidationException` or overridden to the server-trusted context.
  3. Pre-read authorization and multi-tier cache envelope validation inspect `envelope.getTenantId() == principal.getCompanyId()`.

#### Threat 3: Stale Kafka Replay and Zombie Resurrection
* **Vulnerability**: An entity is authoritatively deleted in PostgreSQL, and corresponding OpenSearch documents and caches are evicted. Later, a backup Kafka replay, replay consumer, or delayed event arrives with an older version number.
* **Attack Mechanism**: The delayed update event triggers `executeOpenSearchIndex()`, resurrecting the deleted entity in the search index.
* **Mitigation**:
  1. `SearchTombstone` table stores the aggregate ID, entity type, deletion timestamp, aggregate version, and expiration TTL.
  2. `SearchIngestionWorker` performs a pre-index check `deletionService.isTombstoned(entityType, aggregateId, aggregateVersion)`.
  3. If an active tombstone exists with version $\ge$ event version, the update event is classified as stale and discarded (`SUCCESS_SKIPPED_DUPLICATE`), preventing zombie resurrection.

#### Threat 4: Auxiliary PII Leakage via Typeahead and Popular Searches
* **Vulnerability**: A recruiter searches for a candidate's email (`candidate@domain.com`) or phone number (`+1-555-0199`). Subsequent user searches suggest this query via popular query auto-completion.
* **Attack Mechanism**: Any general user typing `candi...` sees the candidate's personal email in the drop-down suggestion list.
* **Mitigation**:
  1. `SearchPrivacySanitizer.containsPii(query)` inspects queries for email patterns, phone patterns, and national ID patterns.
  2. If PII is detected, `DefaultSearchHistoryService.updatePopularQueryStats()` discards the aggregation, preventing PII from ever entering `search_popular_queries`.

#### Threat 5: Residual Search History Post Account Erasure (GDPR / Privacy Violation)
* **Vulnerability**: A user deletes their HirrApp account, but their search history remains stored in `search_recent_history` and cached in Redis/in-memory caches.
* **Attack Mechanism**: Data controller fails GDPR Article 17 compliance audit; internal support agents or orphaned records can link search activity to the former user ID.
* **Mitigation**:
  1. Central `SearchDataDeletionService.purgeUserData(userId)` synchronously deletes all records from `recentSearchHistoryRepository`, purges associated candidate search projections, and evicts all user-scoped caches.
  2. Dedicated endpoint `/api/v1/search/admin/privacy/purge/user/{userId}` and internal `/internal/v1/search/privacy/purge/user/{userId}` emit auditable, non-PII transaction logs (`GDPR-PURGE-xxxx`).

#### Threat 6: Sensitive Credential and Stack Trace Leakage in Logs and API Errors
* **Vulnerability**: DB connection failures, Redis connection failures, or bad input containing passwords or JWT tokens leak into log aggregators (ELK, CloudWatch) or client error bodies.
* **Attack Mechanism**: Log harvesting by unauthorized internal actors or exposure via client-facing 500 error responses.
* **Mitigation**:
  1. `SearchPrivacySanitizer.maskSensitiveText()` masks Bearer tokens, secrets (`password=...`, `token=...`, `apiKey=...`), emails, phone numbers, and SSNs.
  2. `SearchExceptionHandler` catches all unhandled exceptions and returns standardized `ApiResponse.error("INTERNAL_SERVER_ERROR", ...)` with zero stack trace or database dialect exposure.

