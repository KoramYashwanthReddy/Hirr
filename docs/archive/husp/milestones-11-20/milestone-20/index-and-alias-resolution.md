# Module 20 — Index and Alias Resolution

## 1. Trusted Registry Resolution (`SearchIndexAliasResolver`)
`SearchIndexAliasResolver` resolves every search request exclusively through `SearchEntityRegistry` and `CanonicalIndexRegistry`:
- `SearchEntityType.JOB` -> `IndexFamily.JOB` -> `hirrapp_jobs_read`
- `SearchEntityType.CANDIDATE` -> `IndexFamily.CANDIDATE` -> `hirrapp_candidates_read`
- `SearchEntityType.COMPANY` -> `IndexFamily.COMPANY` -> `hirrapp_companies_read`
- `SearchEntityType.DOCUMENT` -> `IndexFamily.DOCUMENT` -> `hirrapp_documents_read`

## 2. Lifecycle State Enforcement
Before building or executing a query, `SearchIndexAliasResolver.resolveReadAlias(...)` inspects `IndexFamilyMetadata.getLifecycleState()`:
- **Permitted states**: `ACTIVE`, `DEGRADED`, `MIGRATING`, `READ_ONLY`, `RETIRING` (plus `PLANNED` when the in-memory registry has not yet been transitioned by a live provisioner).
- **Rejected states**: `RETIRED`, `FAILED`, and `PROVISIONING`. If an index family is in any of these states, `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`) is thrown immediately.

## 3. Unprovisioned Domain Handling (`RECRUITMENT_CONTENT`)
`SearchEntityType.RECRUITMENT_CONTENT` (`content`) has no `IndexFamily` or OpenSearch mapping schema in Modules 07–11. `SearchIndexAliasResolver` explicitly rejects `RECRUITMENT_CONTENT` with `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`).

