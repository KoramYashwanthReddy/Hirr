# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 07 — Controlled Configuration Activation & Promotion Workflows

---

### 1. The Promotion Lifecycle

Promoting an experimental ranking configuration to active production status transitions the configuration from an experimental trial into the authoritative platform baseline:

```mermaid
sequenceDiagram
    autonumber
    actor Admin as SuperAdmin / Search Architect
    participant Console as Search Governance Console
    participant Service as SearchRankingExperimentService
    participant Engine as SearchRankingExperimentEngine
    participant Registry as Immutable Configuration Store
    participant Audit as Governance Audit Trail

    Admin->>Console: Click "Promote Experiment" (EXP-2026-RELEVANCE)
    Console->>Service: POST /api/v1/search/governance/ranking/experiments/{id}/promote
    Service->>Service: Verify Experiment Status (RUNNING or COMPLETED)
    Service->>Service: Verify Evaluation Outcome == SUCCEEDED
    
    Service->>Registry: Create new production version "v1.1.0" from "v1.1.0-exp"
    Registry-->>Service: Version v1.1.0 registered
    
    Service->>Registry: Mark previous active version "v1.0.0" as DEPRECATED
    Service->>Registry: Mark version "v1.1.0" as ACTIVE
    Service->>Service: Update activeConfigVersion pointer atomically
    
    Service->>Audit: Record CONFIG_PROMOTED & CONFIG_ACTIVATED audit entries
    Service-->>Console: 200 OK (RankingConfigurationDto: v1.1.0, ACTIVE)
    Console-->>Admin: Success Notification: "Production version updated to v1.1.0"
```

---

### 2. Guardrails Against Accidental or Unverified Activation

1. **Mandatory Evaluation Precondition**:
   - Calling `promoteExperiment` on an un-evaluated experiment automatically triggers an evaluation run first. If the evaluation outcome is `FAILED` or `INSUFFICIENT_DATA`, promotion is aborted with `HTTP 422 Unprocessable Entity`.
2. **Immutable Version Assignment**:
   - Experimental configurations carry an `-exp` suffix (e.g. `v1.1.0-exp`).
   - Upon promotion, the system creates a clean canonical production semver (e.g. `v1.1.0`), recording the baseline version as its parent (`parentConfigVersion = "v1.0.0"`).
3. **Atomic Pointer Update**:
   - The active configuration version is tracked using an in-memory `AtomicReference<String>` synchronized across threads and backed by Redis distributed state, guaranteeing zero partial or corrupt configuration reads during concurrent search execution.
4. **Context Retention for Existing Searches**:
   - Ongoing search executions and asynchronous export tasks retain the configuration version in effect at the moment the request was initialized (`searchExecutionId` -> `configurationVersion`), preventing mid-execution scoring shifts.

