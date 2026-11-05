# Module 37: Search Security Threat Model and Defenses

## 1. Threat Scenarios and Mitigations

### 1.1 Threat 1: Tenant Impersonation via Parameter Manipulation
* **Attack**: An attacker authenticates as a recruiter for Company A (`companyId=10`) and sends a search request with `tenantId=20` to access Company B's confidential recruitment documents.
* **Vector**: JSON body payload `{"tenantId": 20}` or URL query parameter `?tenantId=20`.
* **Mitigation**: `SearchAuthorizationService.resolveEffectiveTenantId` checks the incoming `clientRequestedTenantId` against `principal.getCompanyId()`. Unless the caller holds a verified platform admin authority, any mismatch triggers an immediate `AccessDeniedException` (HTTP 403 Forbidden).
* **Automated Test**: `SearchAuthorizationIntegrationTest#testTenantSpoofingRejected` and `SearchAuthorizationServiceTest$TenantIsolationTests#userCannotSpoofTenantId`.

### 1.2 Threat 2: Competitor Intelligence Harvesting via Facets
* **Attack**: A competitor scrapes `/api/v1/search/facets?companyId=20` to discover Company B's salary distributions, active hiring departments, and experience level quotas.
* **Vector**: `GET /api/v1/search/facets?companyId=20` without authentication or with Company A credentials.
* **Mitigation**: `SearchAuthorizationService.assertFacetAccess` mandates that any company-specific facet request must match the authenticated principal's `companyId` or be performed by a platform admin.
* **Automated Test**: `SearchAuthorizationIntegrationTest$FacetShieldingTests#testCompanyFacetsCrossTenantRejected` and `SearchAuthorizationIntegrationTest$FacetShieldingTests#testCompanyFacetsAnonymousRejected`.

### 1.3 Threat 3: Direct Object Reference (IDOR) on Search History
* **Attack**: User 101 attempts to delete or inspect User 102's recent searches by invoking `DELETE /api/v1/search/recent/456`.
* **Vector**: REST resource path traversal targeting other users' primary keys.
* **Mitigation**: All search history data queries and modifications in `SearchHistoryService` are explicitly constrained by `userId`:
  ```sql
  DELETE FROM search_recent_history WHERE id = :id AND user_id = :userId
  ```
  Even if the record exists, the deletion fails silently or is rejected if the record does not belong to the authenticated caller.
* **Automated Test**: `SearchHistoryApiIntegrationTest#testRecentSearchCrossUserIsolation`.

### 1.4 Threat 4: Cache Poisoning and Cross-Tenant Cache Bleed
* **Attack**: Recruiter A searches for "finance manager", which is cached in memory. An unauthenticated user searches for "finance manager" and retrieves cached suggestions containing private candidate names or document titles.
* **Vector**: Shared in-memory cache in autocomplete or search queries.
* **Mitigation**: In `SearchAutocompleteEngine`, the cache key is explicitly composite:
  ```java
  String cacheKey = normQuery + "|" + domainFilter + "|" + effectiveTenantId + "|" + candidateAccess;
  ```
  Unauthenticated callers (`effectiveTenantId=NONE`, `candidateAccess=false`) will never match cache entries produced by an authenticated recruiter (`effectiveTenantId=10`, `candidateAccess=true`).
* **Automated Test**: `SearchAutocompleteApiIntegrationTest#testMultiDomainAutocompleteCacheKeySeparation`.

### 1.5 Threat 5: PII Leakage through Snippets and Previews
* **Attack**: Unprivileged users searching public or candidate text view raw candidate emails or phone numbers in highlighted snippets.
* **Vector**: Search result snippet text returned to UI.
* **Mitigation**: `SearchAuthorizationService.sanitizeSnippet` applies regex-based masking to email addresses and phone numbers unless the caller holds verified recruiter or administrative privileges.
* **Automated Test**: `SearchAuthorizationServiceTest$SnippetSanitizationTests#redactsPiiForUnprivileged`.

