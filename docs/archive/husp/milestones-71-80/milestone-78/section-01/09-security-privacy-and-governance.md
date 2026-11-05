# HUSP Module 78 — Security, Privacy, and Governance

## Multi-Tenant Isolation, Mandatory Business Filter Retention, and Audit Logging

### 1. The Multi-Tenant Security Mandate

A zero-result or low-result state must **never be treated as permission to breach security boundaries**:
- **Tenant Isolation**: When broadening a search or suggesting alternatives, the caller's `companyId` / tenant constraint is **strictly immutable**. No recovery suggestion can broaden a search outside the user's authorized company or organization.
- **Candidate Privacy**: Restricted fields (e.g., candidate phone numbers, internal recruiter notes, confidential compensation discussions) are completely excluded from recovery analysis and diffs.
- **Role-Based Access**: Non-recruiter candidate search retains public visibility limitations regardless of empty outcomes.

---

### 2. Prohibition of Silent Query Mutation

Module 78 strictly forbids:
1. **Silent Query Rewriting**: The search platform will never quietly broaden a query behind the scenes or execute a relaxed query without the recruiter's explicit click.
2. **Fabricated Result Counts**: The engine does not guess or hallucinate predicted match counts for alternative queries. Counts are only reported if measured against actual authorized OpenSearch executions.
3. **Automatic Filter Removal**: Mandatory recruitment requirements (e.g. valid work authorization, legal compliance requirements) are never marked for relaxation.

---

### 3. PostgreSQL Audit Trail (`search_recovery_audits`)

All recovery evaluations and user decisions are recorded in `search_recovery_audits`:
- `user_id` & `company_id`: Track which recruiter encountered restrictions.
- `search_domain`: Candidate or Job.
- `original_query` & `result_count`: Record exact initial failure state.
- `classification`: Classification assigned (`ZERO_RESULTS`, `LOW_RESULTS`, `FILTERED_OUT`, `INVALID_QUERY`).
- `selected_recommendation_id` & `selected_category`: Tracks which recovery strategy was chosen by the recruiter.
- `applied_query`: Records the resulting query executed.
- `created_at` & `applied_at`: Timestamps for analytics and recovery success rates.

