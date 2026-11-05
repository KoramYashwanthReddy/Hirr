# Module 56 — Search Feedback Design

## 1. Explicit Feedback Model
Unlike automated tracking, explicit feedback allows users to provide qualitative evaluation of search relevance.

### Design Principles:
1. **Completely Optional**: Feedback controls are unobtrusive and never block the search workflow.
2. **Structured Categories (No Free Text)**:
   - Prohibits free-text comment fields to prevent users from accidentally typing candidate personal notes, salary discussions, or PII.
   - Constrained to `SearchFeedbackCategory` enumerations:
     - `RELEVANT_RESULTS`
     - `IRRELEVANT_RESULTS`
     - `NO_USEFUL_RESULTS`
     - `INCORRECT_FILTERING`
     - `MISSING_EXPECTED_RESULTS`
     - `OTHER_QUALITY_ISSUE`
3. **Optional Numeric Rating**: Supports an optional 1 to 5 star rating (`ratingScore`).
4. **No Automated Ranking Updates**: Feedback does not automatically adjust search weights or reorder candidate ranks in real time, preventing gaming or ranking bias.

---

## 2. Feedback Schema (`search_feedback_records`)

| Field Name | Type | Description |
|---|---|---|
| `id` | `BIGINT` | Primary Key sequence |
| `feedback_id` | `VARCHAR(64)` | Human-readable identifier (e.g. `FB-2026-1001`) |
| `tenant_id` | `BIGINT` | Tenant ID from authenticated token |
| `user_id` | `BIGINT` | Authenticated user ID |
| `role_category` | `VARCHAR(50)` | User role (`RECRUITER`, `CANDIDATE`, `ADMIN`) |
| `domain` | `VARCHAR(50)` | Search domain (`job`, `candidate`, `company`) |
| `category` | `VARCHAR(50)` | Structured feedback category enum |
| `session_ref` | `VARCHAR(64)` | Masked session reference |
| `search_request_id` | `VARCHAR(64)` | Request correlation ID |
| `rating_score` | `INTEGER` | Optional rating 1–5 |
| `created_at` | `TIMESTAMP` | Submission timestamp |

