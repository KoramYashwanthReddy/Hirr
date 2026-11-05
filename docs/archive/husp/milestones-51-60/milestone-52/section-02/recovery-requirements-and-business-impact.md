# HUSP Module 52 — Recovery Requirements and Business Impact

## 1. Business Impact Analysis (BIA)

The Hirr Unified Search Platform (HUSP) powers mission-critical enterprise recruitment operations across corporate employers, recruitment staffing agencies, and internal hiring managers. An outage or corruption in the search subsystem carries severe operational, regulatory, and contractual consequences.

### Criticality Tiers by Business Function

| Business Capability | Dependency on HUSP | Failure Mode | Severity | Allowable Recovery Window |
| :--- | :--- | :--- | :--- | :--- |
| **Candidate Sourcing & Screening** | Core OpenSearch `hirrapp_candidates` index | Inability to query talent pool; recruiter workflow halt | P1 — High | < 4 hours (Degraded DB search fallback immediate) |
| **Job Posting & Requisition Search** | `hirrapp_jobs` index | Public and internal applicants cannot find open jobs | P2 — Medium | < 2 hours (Degraded DB search fallback immediate) |
| **Corporate / Account Lookup** | `hirrapp_companies` index | Sales and recruitment CRM lookup degradation | P3 — Low | < 8 hours |
| **Application & Resume Search** | `hirrapp_documents` index | Recruiter inability to search parsed CVs | P2 — Medium | < 4 hours |
| **Privacy Compliance (GDPR/CCPA)** | `SearchTombstone` enforcement | Resurrection of deleted data (regulatory fine risk) | **P0 — Critical** | **Zero tolerance (Tombstones strictly enforced)** |

---

## 2. Objective Recovery Targets (RTO / RPO)

### Definitions
- **Recovery Time Objective (RTO)**: The targeted duration of time and service level within which a business process must be restored after a disaster.
- **Recovery Point Objective (RPO)**: The maximum acceptable period in which business data might be lost due to a major incident.

### Target Specifications

| System Component | RTO Class | Target RTO | Target RPO | Justification & Verification Notes |
| :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL (Authoritative)** | Tier 1 | < 15 minutes | < 1 minute | Continuous WAL streaming; PITR restore. Out-of-scope for HUSP application code, managed at DB infra level. |
| **HUSP Business Continuity Mode** | Immediate | < 30 seconds | 0 seconds | Immediate toggle to `LocalProjectionSearchEngine` allows basic keyword and exact-match search against PostgreSQL. |
| **OpenSearch Snapshot Restore** | Tier 2 | < 1 hour | < 6 hours | Snapshot restore provides bulk historical data; requires CDC reconciliation prior to cutover. |
| **Full PostgreSQL Projection Rebuild**| Tier 3 | ~ 2–4 hours | 0 seconds | Complete backfill from relational projections guarantees 100% data freshness and zero data loss. |
| **Cache Tier Eviction** | Real-time | < 10 seconds | N/A | Full cache flush across Guava (L1) and Redis (L2) prevents stale responses. |

---

## 3. Degradation Modes & Impact Matrix

When OpenSearch clusters or pipelines fail, HUSP supports three distinct operational tiers:

```
[ Normal Operation ]
        |
        v (OpenSearch cluster failure detected)
[ Degraded Continuity Mode ] ---> Local SQL Projections (Exact Match / Recruiter Search Active)
        |
        v (Disaster recovery initiated: Reconstruct -> Reconcile -> Verify)
[ Recovery & Consistency Gate ] ---> Shadow Index Provisioning (No production impact)
        |
        v (Consistency verification passed: Tolerance <= 0.001)
[ Atomic Cutover & Cache Purge ] ---> Normal Operation Restored
```

1. **Tier 1 (Normal Operations)**: Low-latency vector and lexical search powered by multi-node OpenSearch clusters with dual-tier caching.
2. **Tier 2 (Degraded Continuity Operations)**: Read queries routed to PostgreSQL projections (`LocalProjectionSearchEngine`). Advanced faceted scoring and semantic embeddings are disabled, but recruiters can continue finding candidates and jobs by name, skill, and status.
3. **Tier 3 (Under Maintenance / Recovery)**: Index rebuild runs in background against isolated shadow indices (`hirrapp_candidates_dr_...`). Public search aliases remain on previous stable index or degraded mode until cutover.

