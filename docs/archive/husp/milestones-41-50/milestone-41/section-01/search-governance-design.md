# HirrApp Unified Search Platform (HUSP) — Module 41 Search Governance Design
## Policy Engine, Operational Limits, and Lifecycle Rules

### 1. Executive Summary

Search governance in HUSP ensures that search operations remain stable, performant, privacy-preserving, and compliant with organizational constraints. Module 41 codifies search governance into explicit policies, distinguishing between configured values, effective runtime values, system defaults, and unavailable settings.

---

### 2. Governance Policy Taxonomy

In compliance with AC-08 and Section 6.1 of the canonical roadmap, the platform distinguishes four categories of parameters:

1. **Configured Values**: Values set explicitly by an authorized administrator through administrative endpoints or Spring environment properties.
2. **Effective Values**: The active runtime parameters currently enforced by search execution ports and request validators.
3. **Default Values**: The immutable baseline settings defined by the application architecture and safety thresholds.
4. **Unavailable / Proposed Settings**: Capabilities not yet implemented or active (e.g. cross-cluster federated replication), which are never represented as active in the UI or API.

---

### 3. Operational Query Limits & Safety Invariants

| Policy Parameter | Default Value | Configurable Range | Effective Enforcement Point |
|---|---|---|---|
| **Default Page Size** | 20 | 1 .. 100 | `UnifiedSearchRequestValidator` / `SearchGovernanceService` |
| **Maximum Page Size** | 50 | 1 .. 100 | `UnifiedSearchRequestValidator` / `SearchGovernanceService` |
| **Maximum Query String Length** | 200 chars | Static (200) | `UnifiedSearchRequestValidator.MAX_QUERY_LENGTH` |
| **Deep Pagination Window Ceiling** | 10,000 | Static (10,000) | `UnifiedSearchRequestValidator.MAX_RESULT_WINDOW` |
| **Max Filters Per Request** | 15 | Static (15) | `UnifiedSearchRequestValidator.MAX_FILTERS` |
| **Prohibited DSL Injection Tokens** | `_index`, `_script`, `_source`, `match_all` | Immutable Allowlist | Request normalization rejects unapproved Lucene AST elements. |

#### Invariant Validation Rule:
When updating query bounds via `PUT /api/v1/search/admin/governance/policies`, the service evaluates:
$$\text{defaultPageSize} \le \text{maxPageSize}$$
If $\text{defaultPageSize} > \text{maxPageSize}$, the request is rejected with HTTP 400 Bad Request, and an audit record is logged with status `REJECTED`.

---

### 4. Index Lifecycle Governance

Managed by `CanonicalIndexRegistry` and `SearchIndexLifecycleManager`:

1. **Canonical Families**:
   - `CANDIDATE`: Physical index `hirrapp_candidates_v1`, read alias `hirrapp_candidates_read`, write alias `hirrapp_candidates_write`.
   - `JOB`: Physical index `hirrapp_jobs_v1`, read alias `hirrapp_jobs_read`, write alias `hirrapp_jobs_write`.
   - `COMPANY`: Physical index `hirrapp_companies_v1`, read alias `hirrapp_companies_read`, write alias `hirrapp_companies_write`.
   - `DOCUMENT`: Physical index `hirrapp_documents_v1`, read alias `hirrapp_documents_read`, write alias `hirrapp_documents_write`.
2. **Lifecycle State Transitions**:
   - `PLANNED` $\rightarrow$ `PROVISIONING` $\rightarrow$ `ACTIVE` (or `FAILED`)
   - `ACTIVE` $\rightarrow$ `DEGRADED`, `MIGRATING`, `READ_ONLY`, `RETIRING`, `FAILED`
   - Transition rules are strictly enforced by `IndexLifecycleState.canTransitionTo(...)`.
3. **Destructive Operations Safeguard**:
   - `destructiveOperationsPermitted` defaults to `false`.
   - Any attempt to delete or truncate an index while this flag is `false` throws an `UnsupportedOperationException("SECURITY REJECTION: Destructive index deletion is strictly forbidden")`.
   - The flag can only be toggled by an authorized platform administrator via `PUT /api/v1/search/admin/governance/policies` with an explicit reason logged in the audit trail.

