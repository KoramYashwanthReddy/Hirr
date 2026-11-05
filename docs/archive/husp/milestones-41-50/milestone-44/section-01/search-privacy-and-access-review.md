# HirrApp Unified Search Platform (HUSP) — Module 44
## Search Privacy, Multi-Tenancy, and Access Control Review

### 1. Multi-Tenant Search Architecture
HirrApp operates as a multi-tenant platform where multiple companies, recruiters, candidates, and guest visitors execute concurrent search queries over shared search clusters and databases.

Tenant isolation is maintained across three independent enforcement layers:
1. **Network & Filter Boundary**: `SearchSecurityConfiguration` and `SearchJwtAuthenticationFilter`.
2. **API & Request Validation Boundary**: `UnifiedSearchRequestValidator` and `DefaultSearchAuthorizationService`.
3. **Execution & Cache Boundary**: `DefaultUnifiedSearchExecutionAdapter` and `DualTierSearchCacheManager`.

---

### 2. Tenant Context Resolution Rules
* **Client Tenant Spoofing Prevention**:
  A client can never bypass tenant isolation by injecting `tenantId: 99` into search query parameters or request bodies.
* **Server-Authoritative Context**:
  The effective tenant ID is extracted directly from the authenticated `SearchPrincipal.getCompanyId()`.
* **Validation Logic (`UnifiedSearchRequestValidator`)**:
  ```java
  Long effectiveTenantId = resolveAndValidateTenantContext(
          request.getTenantId(), normalizedFilterMap, validatedEntities, principal
  );
  ```
  - For candidate/jobseeker users (`principal.getCompanyId() == null`), tenant-scoped entities (`DOCUMENT`) are rejected with `SearchAuthorizationException`.
  - For recruiter/admin users (`principal.getCompanyId() != null`), `request.getTenantId()` must either match the principal's company ID or be omitted. If an attacker supplies a divergent company ID, the request is rejected with `VALIDATION_ERROR`.

---

### 3. Role-Based Search Domain Access Control Matrix

| User Role | Global Search (`POST /api/v1/search`) | Job Search (`/api/v1/search/jobs`) | Company Search (`/api/v1/search/companies`) | Candidate Search (`/api/v1/search/candidates`) | Document Search (`DOCUMENT`) | Admin Privacy & Governance (`/api/v1/search/admin/**`) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Anonymous / Guest** | Permitted (Public only) | Permitted (Active jobs) | Permitted (Active companies) | **FORBIDDEN (403)** | **FORBIDDEN (403)** | **FORBIDDEN (403)** |
| **Candidate / Jobseeker** | Permitted (Public only) | Permitted (Active jobs) | Permitted (Active companies) | **FORBIDDEN (403)** | **FORBIDDEN (403)** | **FORBIDDEN (403)** |
| **Recruiter** | Permitted (Public + Tenant) | Permitted | Permitted | **PERMITTED (Public only)** | **PERMITTED (Own tenant only)** | **FORBIDDEN (403)** |
| **Hiring Manager** | Permitted (Public + Tenant) | Permitted | Permitted | **PERMITTED (Public only)** | **PERMITTED (Assigned jobs only)** | **FORBIDDEN (403)** |
| **Company Admin / Owner** | Permitted (Public + Tenant) | Permitted | Permitted | **PERMITTED (Public only)** | **PERMITTED (Own tenant only)** | **FORBIDDEN (403)** |
| **Platform Administrator** | Permitted (All domains) | Permitted | Permitted | **PERMITTED (All)** | **PERMITTED (All)** | **PERMITTED (Full access)** |
| **Internal Service** | Permitted (Full access) | Permitted | Permitted | **PERMITTED (All)** | **PERMITTED (All)** | **PERMITTED (Full access)** |

---

### 4. Search Privacy in History & Auto-Suggestions

#### 4.1 Personal Recent Search History
- In `DefaultSearchHistoryService`:
  ```java
  recentSearchHistoryRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
  ```
- Personal search history is strictly partitioned by `userId`.
- No user can view, inspect, or delete another user's search history.
- History deletion (`DELETE /api/v1/search/recent/{id}`) verifies ownership:
  ```java
  Optional<RecentSearchHistory> existing = recentSearchHistoryRepository.findByIdAndUserId(historyId, userId);
  if (existing.isEmpty()) throw new ResourceNotFoundException("Search history entry not found or access denied");
  ```

#### 4.2 Popular Query Aggregations & Typeahead Leakage Defense
- `SearchPrivacySanitizer.containsPii(query)` checks every query submitted for:
  - Valid RFC email patterns
  - E.164 and localized phone numbers
  - US SSN / National Identification patterns
- If any PII pattern is matched:
  - The search is still executed for the authorized user.
  - The personal search is saved in the user's private history.
  - **Crucial Defense**: The query is blocked from `updatePopularQueryStats()`. It never enters `search_popular_queries` and is never suggested to other users in autocomplete.

