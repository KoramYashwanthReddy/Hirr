# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 04 — Deterministic Assignment & Multi-Tenant Isolation

---

### 1. The Critical Need for Deterministic Assignment

In search A/B testing, assigning users to experimental configurations purely at random per request creates severe operational problems:
* A recruiter searching for "Senior Java Engineer" might see Candidate A at rank #1 on page 1, but upon clicking page 2 or refreshing 5 seconds later, see completely reshuffled candidates because their second request landed in the baseline group.
* Cross-request inconsistency confuses users, destroys search productivity, and invalidates click-through and dwell-time evaluation telemetry.

HUSP implements **deterministic, sticky assignment**: an entity (user or tenant) consistently maps to the exact same configuration group for the duration of the experiment.

---

### 2. Supported Assignment Strategies

```mermaid
flowchart TD
    Req[Incoming Search Execution Context] --> StrategySelect{Experiment Assignment Strategy}

    StrategySelect -->|DETERMINISTIC_USER_HASH| UserHash[Hash User ID + ExpId % 100]
    StrategySelect -->|DETERMINISTIC_TENANT_HASH| TenantHash[Hash Tenant ID + ExpId % 100]
    StrategySelect -->|PERCENTAGE_ALLOCATION| GeneralHash[Composite Hash % 100]
    StrategySelect -->|EVALUATION_DATASET_ONLY| OfflineOnly[0% Live Traffic / Offline Benchmark Only]

    UserHash --> Comp{Hash < Allocation% ?}
    TenantHash --> Comp
    GeneralHash --> Comp
    OfflineOnly --> Baseline[Assign Baseline Version v1.0.0]

    Comp -->|Yes| ExpVer[Assign Experimental Version v1.1.0-exp]
    Comp -->|No| Baseline
```

### Assignment Strategies Matrix

| Strategy Key | Entity Key Hashed | Typical Use Case | Cross-Tenant Guarantee |
| :--- | :--- | :--- | :--- |
| **`DETERMINISTIC_USER_HASH`** | `(expId, "user", userId)` | Recruiter-facing experiments where individual users must experience a uniform ranking order. | Strict. User belongs to 1 tenant. |
| **`DETERMINISTIC_TENANT_HASH`** | `(expId, "tenant", tenantId)` | Enterprise customer evaluations where all recruiters in an organization must observe identical candidate orderings. | Absolute. Entire tenant maps to same bucket. |
| **`PERCENTAGE_ALLOCATION`** | `(expId, userId, tenantId)` | Broad exploratory experiments across anonymous or mixed sessions. | Isolated. Does not cross data boundaries. |
| **`EVALUATION_DATASET_ONLY`** | None (traffic stays on baseline) | Staged candidates undergoing synthetic benchmark validation prior to live traffic exposure. | 100% production traffic on baseline. |

---

### 3. Multi-Tenant Isolation & Candidate Privacy Preservation

A ranking experiment influences **only the ordering of authorized results**, never which results are returned:
* **Tenant Isolation Guarantee**: Search filters automatically inject `tenant_id = :currentTenantId`. An experimental ranking configuration cannot access, score, or retrieve candidates across tenant boundaries.
* **Candidate Eligibility Guarantee**: Candidates marked `CONFIDENTIAL`, inactive, unverified, or restricted by GDPR privacy settings remain strictly excluded by downstream PostgreSQL specifications and OpenSearch filter queries before ranking scoring occurs.
* **Strict Separation of Eligibility & Scoring**: Factor weights never override candidate eligibility checks (`strictEligibilitySeparation = true`).

