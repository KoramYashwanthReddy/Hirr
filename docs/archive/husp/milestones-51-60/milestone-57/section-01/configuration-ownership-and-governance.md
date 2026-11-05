# Module 57 — Configuration Ownership and Governance Model

## 1. Ownership Matrix

Search configuration settings are governed according to strict enterprise responsibility boundaries:

```mermaid
flowchart TD
    subgraph PlatformAdmins [Platform Engineering & SRE (ROLE_ADMIN / SUPERADMIN)]
        CapacitySettings[Bulkhead Capacity & Timeouts]
        ReliabilitySettings[Retry Policies & Circuit Breakers]
        FeatureToggles[Platform Feature Flags]
        RollbackAuthority[Configuration Rollback Authority]
    end

    subgraph SearchSpecialists [Search Relevance Specialists & Architects]
        RankingWeights[Candidate, Job, Company Ranking Weights]
        FieldBoosts[BM25 / Exact / Prefix Field Boosts]
        DiversificationSettings[Cross-Domain Blending & Deduplication]
    end

    subgraph TenantAdmins [Company Admins & Recruiters (NO ACCESS TO GLOBAL CONFIG)]
        TenantQueries[Authorized Search Execution]
        TenantFeedback[Optional Search Quality Feedback]
    end
```

---

## 2. Governance Roles and Responsibilities

1. **Platform Administrator (`ROLE_ADMIN`, `ROLE_SUPERADMIN`)**:
   - Authority to propose, validate, activate, and roll back global search configuration.
   - Responsible for capacity limits, bulkhead thresholds, and operational feature flags.
2. **Search Relevance Specialist**:
   - Responsible for benchmarking and proposing ranking weight adjustments.
   - Must provide deterministic benchmark evaluation evidence (NDCG@10, Precision@10) prior to proposing ranking changes.
3. **Company Admin / Recruiter**:
   - **Zero authority to modify platform search configuration.**
   - All endpoints under `/api/v1/search/admin/configuration/**` strictly reject company-level users with HTTP 403 Forbidden.

