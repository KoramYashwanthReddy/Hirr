# HUSP Module 62 — Supported Search Intents

## 1. Intent Classification Architecture

Search intent represents the user's primary informational goal. Rather than relying on fuzzy or probabilistic classification, HUSP uses deterministic keyword and phrase boundary triggers mapped directly to the five primary search domains within HirrApp.

---

## 2. Supported Search Intents

| Search Intent | Target Domain | Trigger Patterns | Example User Input | Output Domain & Routing |
| :--- | :--- | :--- | :--- | :--- |
| `CANDIDATE_DISCOVERY` | `CANDIDATE` | `candidate`, `candidates`, `developer`, `developers`, `engineer`, `engineers`, `specialist`, `architect`, `who know`, `with experience` | `"Find Java developers with 3 years of experience in Hyderabad."` | Sets domain to `CANDIDATE`; filters applied to profile index. |
| `JOB_DISCOVERY` | `JOB` | `job`, `jobs`, `opening`, `openings`, `role`, `roles`, `hiring for`, `active jobs`, `vacancy`, `vacancies` | `"Find active Java developer jobs in Hyderabad."` | Sets domain to `JOB`; filters applied to job requisition index. |
| `COMPANY_DISCOVERY` | `COMPANY` | `company`, `companies`, `employer`, `employers`, `organization`, `organizations`, `firm`, `firms`, `hiring` | `"Companies hiring backend developers."` | Sets domain to `COMPANY`; filters applied to company directory index. |
| `DOCUMENT_DISCOVERY` | `DOCUMENT` | `document`, `documents`, `policy`, `policies`, `handbook`, `contract`, `agreement`, `pdf`, `guide`, `guideline` | `"Find recruitment policy documents and guidelines."` | Sets domain to `DOCUMENT`; filters applied to secure docs index. |
| `UNIVERSAL_DISCOVERY` | `ALL` | No specific domain marker, or contains conflicting domain markers across multiple categories. | `"Java Spring Boot in Hyderabad"` | Sets domain to `ALL`; federates across candidate, job, company, and doc indices. |

---

## 3. Intent Resolution Rules & Priority

1. **Precedence Hierarchy**:
   - Explicit domain markers in natural language take immediate precedence over ambient keywords.
   - For example:
     - `"Find active Java developer jobs in Hyderabad"` contains both `developer` and `jobs`. Because `jobs` / `active jobs` is the root noun phrase being requested, the intent resolves to `JOB_DISCOVERY`.
     - `"Companies hiring backend developers"` contains both `companies` and `developers`. The subject of the search is the companies doing the hiring; the intent resolves to `COMPANY_DISCOVERY`.
2. **Deterministic Fallback**:
   - If a sentence contains no known intent keywords, or if multiple competing domain nouns have equal weight without an operative verb, the engine sets `SearchIntentType.UNIVERSAL_DISCOVERY` with confidence `PARTIAL_INTERPRETATION` or `EXACT_MATCH` (depending on entity completeness).
3. **Role-Based Authorization Constraints**:
   - Even if the user's intent is parsed as `CANDIDATE_DISCOVERY` or `DOCUMENT_DISCOVERY`, the downstream authorization filter (`SearchAuthorizationService` / `MultiTenantSecurityInvariants`) strictly validates the user's role:
     - Non-recruiter/member searching for candidates is gracefully intercepted with `403 Forbidden` ("Access Restricted: Talent database requires recruiter authorization") and prompted to search for `Jobs` or `Companies`.

