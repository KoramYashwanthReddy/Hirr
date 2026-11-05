# Module 56 — Privacy-Aware Analytics Event Model

## 1. Principles of Privacy-by-Design
In accordance with Module 56 Section 3 Rules 9–14:
- **No Raw Search Query Persistence**: Query text is not persisted in analytics event tables to protect confidential hiring intentions and candidate privacy.
- **No Candidate Personal Information**: Candidate names, email addresses, phone numbers, addresses, resumes, and candidate IDs are completely prohibited from event payloads.
- **Pseudonymous Session Reference**: Session references are salted and masked (`sess-<hash>`), preventing correlation with long-term user identities.
- **Tenant Context Immutability**: `tenantId` is extracted solely from the authenticated server-side `SearchPrincipal.getCompanyId()`.

---

## 2. Event Model Schema (`search_analytics_events`)

| Field Name | Type | Constraints | Description & Privacy Treatment |
|---|---|---|---|
| `id` | `BIGINT` | Primary Key | Synthetic auto-increment sequence |
| `event_id` | `VARCHAR(64)` | Unique, Not Null | Random UUID generated per event |
| `event_type` | `VARCHAR(50)` | Not Null | Bounded enum (`SEARCH_PERFORMED`, `SEARCH_ZERO_RESULTS`, etc.) |
| `domain` | `VARCHAR(50)` | Not Null | Canonical search domain (`job`, `candidate`, `company`, `all`) |
| `tenant_id` | `BIGINT` | Nullable | Authenticated company ID (null for public candidate searches) |
| `role_category` | `VARCHAR(50)` | Not Null | High-level role enum (`RECRUITER`, `CANDIDATE`, `ADMIN`) |
| `session_ref` | `VARCHAR(64)` | Nullable | One-way masked session identifier (`sess-<hash>`) |
| `result_count` | `INTEGER` | Not Null | Integer count of search hits returned |
| `latency_ms` | `BIGINT` | Not Null | Round-trip search latency in milliseconds |
| `applied_filter_count`| `INTEGER` | Not Null | Count of active facet filters (e.g., location, experience) |
| `is_zero_result` | `BOOLEAN` | Not Null | Flag indicating zero matching records returned |
| `is_refinement` | `BOOLEAN` | Not Null | Flag indicating modified query/filter in existing session |
| `created_at` | `TIMESTAMP` | Not Null | Timestamp of interaction |

---

## 3. Explicit Privacy Prohibitions
The following attributes are **strictly excluded** from analytics models:
- ❌ Raw query text (e.g. `"VP Engineering Bangalore female"`)
- ❌ Candidate IDs (e.g. `candidate_id = 9812`)
- ❌ User email addresses, phone numbers, or residential addresses
- ❌ Free-form recruiter notes or resume snippets
- ❌ Plaintext authorization tokens or bearer tokens

