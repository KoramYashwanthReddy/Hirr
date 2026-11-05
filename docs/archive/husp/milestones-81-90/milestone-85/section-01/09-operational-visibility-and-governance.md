# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 09 — Operational Visibility, UI Governance & Audit Trail

---

### 1. Search Governance Console Integration

Module 85 introduces the **9th Governance Tab**: **Ranking Experiments & Rollback** in the Super Admin Search Governance Console (`frontend/app/superadmin/search-governance/`):

```mermaid
flowchart TD
    subgraph UI [Search Governance Console - Tab 9]
        HeaderCards[Overview Telemetry Cards: Active Version, Running Experiments, Rollback Targets, Consistency]
        ActiveWeights[Active Production Factor Weights Breakdown & Rules]
        ExperimentsTable[Live & Staged Ranking Experiments Table]
        ComparisonSandbox[Side-by-Side IR Metrics & Criteria Sandbox]
        DiffTool[Configuration Version Diff Inspector]
        RollbackCard[Emergency Rollback Manager & Target Selector]
        AuditTable[Configuration Rollback & Experiment Audit History]
    end

    subgraph BackendAPI [Module 85 REST Endpoints]
        GET_Overview[/api/v1/search/governance/ranking/overview]
        GET_Configs[/api/v1/search/governance/ranking/configurations]
        GET_Active[/api/v1/search/governance/ranking/configurations/active]
        GET_Diff[/api/v1/search/governance/ranking/configurations/compare]
        GET_Exps[/api/v1/search/governance/ranking/experiments]
        POST_Eval[/api/v1/search/governance/ranking/experiments/{id}/evaluate]
        POST_Promote[/api/v1/search/governance/ranking/experiments/{id}/promote]
        POST_Rollback[/api/v1/search/governance/ranking/rollback]
        GET_Rollbacks[/api/v1/search/governance/ranking/rollback/history]
    end

    HeaderCards --> GET_Overview
    ActiveWeights --> GET_Active
    ExperimentsTable --> GET_Exps
    ComparisonSandbox --> POST_Eval
    ComparisonSandbox --> POST_Promote
    DiffTool --> GET_Diff
    RollbackCard --> POST_Rollback
    AuditTable --> GET_Rollbacks
```

---

### 2. UI Functional Components & Capabilities

1. **Active Configuration Breakdown**:
   - Visualizes all active factor weights as distinct badges (`REQUIRED_SKILLS: 0.35`, `RELEVANT_EXPERIENCE: 0.25`, etc.).
   - Explicitly displays the deterministic tie-breaking rule: `validRankScore DESC -> retrievalOrderIndex ASC -> entityId ASC`.
   - Confirms strict tenant eligibility isolation.

2. **Live Experiments Table**:
   - Displays Experiment ID, Name, Target Category (`PEOPLE`, `JOB`), Baseline Version, Experimental Version, Strategy & Allocation (`DETERMINISTIC_USER_HASH (50%)`), Status badge (`RUNNING`, `COMPLETED`, `DRAFT`).
   - One-click actions:
     - `Evaluate`: Triggers Information Retrieval benchmark calculation and opens side-by-side scorecard.
     - `Promote`: Initiates atomic production promotion if criteria are satisfied.

3. **Side-by-Side IR Evaluation Sandbox**:
   - Renders a multi-metric scorecard comparing Precision@10, Recall@10, MRR, NDCG@10, and P95 Latency.
   - Highlights positive deltas in green (`+2.59%`) and negative deltas in red.
   - Evaluates each predefined success criterion against observed numbers with pass/fail visual tags.
   - Displays narrative recommendation (`PROMOTE`, `REVISE_CONFIG`).

4. **Configuration Version Diff Tool**:
   - Allows operators to select any two configuration versions (e.g. `v1.0.0` vs `v1.1.0-exp`) and instantly view exact factor weight deltas, added/removed factors, and structural changes.

5. **Emergency Rollback Management Card**:
   - Red-themed administrative action card allowing authorized operators to select a validated rollback target (`v0.9.0`), input a mandatory justification note, and execute an atomic restoration with a single click.

---

### 3. Comprehensive Audit Trail

All actions generate immutable audit log records (`RankingAuditRecordDto`):
* `auditId`: Unique cryptographic identifier (`AUDIT-XXXXXXXX`).
* `action`: `CONFIG_CREATED`, `CONFIG_ACTIVATED`, `CONFIG_PROMOTED`, `EXPERIMENT_LAUNCH`, `EXPERIMENT_EVALUATED`, `ROLLBACK_EXECUTED`, `SAFEGUARD_TRIGGERED`.
* `entityType`: `CONFIGURATION`, `EXPERIMENT`, `ROLLBACK`.
* `entityId`, `version`, `operator`, `notes`, `timestamp`.

