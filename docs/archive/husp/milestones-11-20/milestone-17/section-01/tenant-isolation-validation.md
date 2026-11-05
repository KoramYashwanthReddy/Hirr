# Module 17 — Tenant Isolation Validation

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Multi-Tenant Scoping and Verification

Tenant isolation is an absolute invariant across HirrApp and HUSP:

1. **Tenant-Scoped Entities:**
   - Domains `JOB` and `DOCUMENT` are tenant-scoped (`family.isTenantScoped() == true`).
   - Every document envelope must carry a valid, positive `companyId` (tenant ID).
   - If `companyId` is null or zero:
     - **Finding:** `RULE_TENANT_MISSING_TENANT_ID` (Severity: `CRITICAL`).

2. **Cross-Tenant Leakage Detection:**
   - When a specific tenant scope is provided or when comparing source state with indexed state:
   - If the indexed document has `companyId` differing from the authoritative PostgreSQL record:
     - **Finding:** `RULE_TENANT_ISOLATION_MISMATCH` / `RULE_TENANT_COMPANY_ID_MISMATCH` (Severity: `CRITICAL`).

3. **Index Routing Invariant:**
   - Confirms that documents are addressed exclusively via canonical write aliases:
     - `hirrapp_jobs_write`
     - `hirrapp_candidates_write`
     - `hirrapp_companies_write`
     - `hirrapp_documents_write`
   - Unapproved index names or cross-family routing immediately trigger `RULE_TENANT_UNAPPROVED_INDEX_TARGET` or `RULE_TENANT_INDEX_ROUTING_MISMATCH` (Severity: `CRITICAL`).

