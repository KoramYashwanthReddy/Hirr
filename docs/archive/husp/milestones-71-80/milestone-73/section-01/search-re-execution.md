# Search Re-Execution Engine & Permission Semantics

## 1. Principles of Safe Re-Execution

Re-executing an old search must never rely on cached permissions, stale roles, or bypass tenancy checks:
1. **Live Security Context**: The system evaluates the caller's active token and `UserPrincipal`. If a recruiter lost access to an organization or candidate pool, re-execution strictly enforces the current boundary.
2. **Deterministic Evaluation**: Re-executing a search executes through the standard `CandidateSearchService`, guaranteeing identical relevance algorithms and ranking without AI hallucination.
3. **Personalization Integration**: Active Module 71 personalized search preferences are applied at re-execution time, optimizing relevance based on current user preference weights.

---

## 2. Telemetry & Source Attribution

Whenever a search is re-executed:
- The execution source is recorded as `RE_EXECUTION` (for history re-runs) or `TEMPLATE_EXECUTION` (for template runs).
- A brand new record is appended to `search_execution_histories` capturing current duration, result count, and timestamp.
- The original record is preserved intact for audit trail compliance.

