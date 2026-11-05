# Module 51 — Security and Tenant Isolation Verification (Scope H)

## 1. Security Context & RBAC Boundaries

All migration and zero-downtime reindexing endpoints (`/api/v1/search/admin/migration/**`) are strictly privileged:
- Protected with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.
- Company Admins, Company Owners, Recruiters, Interviewers, Candidates, and unauthenticated public callers are rejected with **403 Forbidden**.
- All administrative invocations log the actor's identity, timestamp, and W3C correlation ID.

---

## 2. Multi-Tenant Isolation Posture in Replacement Indices

Tenant isolation is preserved across migrations through:
1. **Mandatory Tenant Partitioning**:
   - For tenant-scoped families (`JOB`, `DOCUMENT`), every indexed document must contain a valid `tenantId` (or `companyId`).
   - Historical extractors validate tenancy context before emitting documents to `v2`.
2. **Server-Side Tenant Injection**:
   - `SearchRetrievalService` continues injecting tenant filters into Elasticsearch query clauses:
     ```json
     { "term": { "tenantId": 10 } }
     ```
   - Searches executed against the replacement index (`v2`) remain strictly sandboxed to the caller's authorized tenant boundary.
3. **Cross-Tenant Data Leakage Verification**:
   - Automated tests confirm that tenant A cannot view tenant B's records in the migrated index under any query permutation.

