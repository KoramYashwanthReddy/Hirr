# HirrApp Unified Search Platform (HUSP) — Module 42
## Search Metadata, Facet Intelligence Shielding, and PII Sanitization Review

### 1. Scope & Objectives
This review evaluates the security boundaries protecting non-result search metadata, including:
* Facet aggregations (salary distributions, department headcounts, company size)
* Typeahead and autocomplete suggestions
* Query suggestions and popular searches
* Search history isolation
* Snippet and highlight PII sanitization

---

### 2. Facet Intelligence Shielding
Search facets expose aggregated business intelligence that could reveal sensitive organizational metrics if unshielded:

#### 2.1 Global vs Company-Specific Facets
* **Global Facets (`GET /api/v1/search/facets`)**: Permitted for public consumption. Exposes aggregate distribution across public jobs and companies (e.g. work mode percentages, general location buckets).
* **Company-Specific Facets (`GET /api/v1/search/facets?companyId=XYZ`)**:
  - Unauthenticated callers: **Forbidden (403)**.
  - Callers from competing companies (`principal.companyId != XYZ`): **Forbidden (403)**.
  - Authorized company members (`principal.companyId == XYZ`): **Permitted (200)**.
  - Platform administrators: **Permitted (200)**.

#### 2.2 Prohibited Facet Fields
To prevent metadata leakage, the following internal fields are barred from public facet aggregation:
* `salaryMin` / `salaryMax` internal band identifiers
* Candidate PII, email domains, and phone area codes
* Internal document IDs, storage paths, and cryptographic hashes
* Internal scoring models, weights, and query plan metadata

---

### 3. Autocomplete and Suggestion Privacy Boundaries

#### 3.1 Domain-Filtered Typeahead
* When requesting candidate suggestions (`GET /api/v1/search/autocomplete?domain=candidate`):
  - Strictly requires recruiter or platform admin authorization (`isRecruiterOrAdmin`).
  - Anonymous users, general users, and interviewers receive **HTTP 403 Forbidden**.
* When requesting cross-domain typeahead (`domain` parameter omitted):
  - `SearchAutocompleteEngine.resolveTargetDomains` evaluates the caller's credentials.
  - Unprivileged callers receive suggestions from `JOB` and `COMPANY` only. `CANDIDATE` and `DOCUMENT` suggestions are filtered out server-side.

#### 3.2 Popular Searches & Query Suggestions
* Popular search aggregations (`/api/v1/search/popular`) only register public, approved query tokens.
* Queries containing PII (emails, phone numbers, SSNs) or prohibited tokens are discarded from aggregation pipelines.

---

### 4. User-Isolated Search History
* Search history endpoints (`GET /api/v1/search/recent`, `DELETE /api/v1/search/recent`) require authenticated user context.
* Retrieval is strictly partitioned by `userId` (derived from signed JWT).
* Cross-user access is impossible; users can never read, modify, or clear another user's search history.

---

### 5. Snippet & Highlight PII Sanitization

#### 5.1 Redaction Strategy
To prevent accidental leakage of sensitive candidate contact information in public search snippets:
* `DefaultSearchAuthorizationService.sanitizeSnippet` applies deterministic regex matching:
  - **Emails**: Replaced with `[REDACTED_EMAIL]`.
  - **Phone Numbers**: Replaced with `[REDACTED_PHONE]`.
* **Privileged Bypass**: When the authenticated caller is a verified recruiter or platform administrator, raw snippets are preserved to enable normal candidate evaluation and outreach workflows.
* Verified by unit and integration tests across anonymous, candidate, recruiter, and administrator personas.

