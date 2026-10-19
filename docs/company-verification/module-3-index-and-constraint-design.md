# Module 3 — Index and Constraint Design

## Indexing Strategy
To guarantee predictable, sub-millisecond query performance across high-volume verification workloads and tenant portals, the database design introduces tailored composite and single-column indexes.

---

## Index Inventory

| Table | Index Name | Indexed Columns | Index Type | Query Pattern Optimized |
| :--- | :--- | :--- | :--- | :--- |
| `company_verification_cases` | `idx_verif_cases_comp_status` | `(company_id, status)` | Composite B-Tree | Tenant portal case lookups and active case status verification. |
| `company_verification_cases` | `idx_verif_cases_wf_ver` | `(workflow_version_id)` | B-Tree | Finding cases governed by a particular workflow version. |
| `company_verification_cases` | `idx_verif_cases_number` | `(case_number)` | Unique B-Tree | Direct external business lookup by case number. |
| `verification_stages` | `idx_verif_stages_key` | `(stage_key)` | B-Tree | Stage retrieval by stage key (e.g. `COMPANY_IDENTITY`). |
| `verification_stages` | `idx_verif_stages_case_seq` | `(verification_case_id, sequence)` | Composite B-Tree | Ordered retrieval of stage execution pipeline. |
| `verification_documents` | `idx_verif_docs_stage_id` | `(verification_stage_id)` | B-Tree | Fetching statutory documents attached to a specific stage. |
| `verification_documents` | `idx_verif_docs_case_id` | `(verification_case_id)` | B-Tree | Fetching all case-level evidence for compliance audit. |
| `verification_documents` | `idx_verif_docs_type` | `(document_type)` | B-Tree | Filtering evidence by statutory document category. |
| `verification_reviews` | `idx_verif_reviews_stage_id`| `(verification_stage_id)` | B-Tree | Loading review history for an individual stage. |
| `verification_reviews` | `idx_verif_reviews_created` | `(created_at DESC)` | B-Tree | Chronological display of review adjudications. |
| `verification_audit_events` | `idx_verif_audit_stage_id` | `(verification_stage_id)` | B-Tree | Loading audit transitions for a specific stage. |
| `verification_audit_events` | `idx_verif_audit_created` | `(created_at DESC)` | B-Tree | Rapid retrieval of latest chronological audit trail. |

---

## Integrity Constraints

1. **Foreign Key Integrity**:
   - `company_verification_cases.company_id` -> `companies(id)` `ON DELETE RESTRICT` (prevents deleting a company while verification history exists).
   - `company_verification_cases.workflow_version_id` -> `verification_workflow_versions(id)` `ON DELETE RESTRICT` (published workflow versions cannot be dropped while governing cases).
   - `verification_stages.verification_case_id` -> `company_verification_cases(id)` `ON DELETE CASCADE`.
   - `verification_documents.verification_case_id` -> `company_verification_cases(id)` `ON DELETE RESTRICT` (statutory evidence must not be accidentally purged).
   - `verification_reviews.reviewer_id` -> `users(id)` `ON DELETE RESTRICT`.

2. **Uniqueness Constraints**:
   - `company_verification_cases(case_number)`: Guarantees global uniqueness of human-readable case IDs.
   - `verification_workflow_definitions(workflow_key)`: Unique workflow namespace.
   - `verification_workflow_versions(workflow_definition_id, version_number)`: Prevents duplicate version numbers within a workflow definition.

3. **Check & Nullability Constraints**:
   - Mandatory foreign keys (`company_id`, `owner_user_id`, `reviewer_id`) are non-nullable.
   - Statutory files must have `original_file_name`, `mime_type`, and `file_size` populated.
