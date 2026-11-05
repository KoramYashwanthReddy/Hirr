# MODULE 11: INDEX ISOLATION ARCHITECTURE

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This architecture decision record evaluates multi-tenant search index isolation strategies for HUSP, documenting the formal selection of **Strategy A: Shared Logical Indexes with Tenant-Aware Document Metadata and Mandatory Server-Side Query Scoping**.

---

## 2. Evaluation of Architectural Strategies

### Strategy A: Shared Logical Indexes with Tenant-Aware Documents (SELECTED)
* **Design**: All tenants share the canonical domain index families (`hirrapp_candidates_v1`, `hirrapp_jobs_v1`, `hirrapp_companies_v1`, `hirrapp_documents_v1`). Documents carry immutable `companyId` and `tenantId` fields. Public searches query across active public documents; recruiter queries append server-side `companyId` filters.
* **Advantages**:
  * Shard scalability: Cluster maintains only 4 primary shards rather than thousands.
  * Operational simplicity: Unified mapping updates and alias transitions.
  * Cross-tenant discovery: Candidates can search jobs across all companies in a single query.
* **Risks & Mitigation**:
  * Cross-tenant data leakage risk mitigated by mandatory server-side query filters enforced by `TenantContextValidator` and Spring Security JWT claims.

### Strategy B: Dedicated Physical Indexes Per Tenant (REJECTED)
* **Design**: Each company receives separate physical indexes (e.g., `hirrapp_jobs_company_42_v1`).
* **Fatal Flaw (Shard Explosion)**: In an enterprise SaaS environment with 5,000 employers, maintaining 4 index families would create $5,000 \times 4 = 20,000$ indices. OpenSearch cluster guidelines recommend $< 1,000$ shards per node; 20,000 indices would cause catastrophic JVM heap exhaustion, cluster state lockups, and unviable operational overhead.
* **Search Impairment**: Candidate public job search would require multi-index wildcard queries (`hirrapp_jobs_*_read`) spanning thousands of shards, degrading P95 query latency beyond acceptable bounds.

### Strategy C: Hybrid Virtual Namespace (RESERVED)
* **Design**: Shared indexes for standard SaaS tenants; filtered aliases or dedicated indices only for exceptional air-gapped compliance contracts.

---

## 3. Formal Architectural Decision

**Decision**: HUSP adopts **Strategy A (Shared Logical Indexes with Tenant-Aware Document Metadata)** as the standard enterprise baseline.

### Mandatory Security Controls Enforced:
1. **Server-Side Enforcement**: Client-supplied tenant IDs or headers are never trusted. The search service extracts `companyId` directly from the authenticated JWT token.
2. **Deterministic Partition Keys**: Tenant-scoped documents must provide a non-null, positive `companyId`.
3. **Defense-in-Depth**: Query builders automatically append term filters:
   ```json
   { "term": { "companyId": 42 } }
   ```

