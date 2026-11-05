# Module 51 — Application Index Compatibility (Scope G)

## 1. Schema Backward and Forward Compatibility

When migrating search indices to an evolved schema (e.g. adding new filterable facets, custom analyzers, or updated embedding vectors):
- **Envelope Stability**: `SearchDocumentEnvelope` maintains required core fields:
  `id`, `entityType`, `sourceId`, `schemaVersion`, `title`, `content`, `visibility`, `tenantId`, `companyId`, `attributes`, `createdAt`, `updatedAt`.
- **Dynamic Strict Posture**:
  New fields must be declared explicitly in the mapping JSON. Unmapped fields are rejected by OpenSearch rather than dynamically creating ambiguous mappings.
- **Additive Evolution Rules**:
  - New fields can be added with default `null` or empty lists.
  - Existing fields must not be removed or renamed across consecutive schema versions.
  - Field type changes (e.g. `keyword` to `text` or `integer` to `long`) require reindexing to a new physical index version (`v(N+1)`).

---

## 2. Search Retrieval Independence

The search retrieval layer (`SearchRetrievalService`, `SearchIndexAliasResolver`):
- Never constructs queries targeting hardcoded physical index strings (`hirrapp_jobs_v1`).
- Queries always target canonical aliases (`hirrapp_jobs_read`).
- As aliases swap instantaneously in OpenSearch, application microservice instances continue executing queries without code deployments or configuration changes.

