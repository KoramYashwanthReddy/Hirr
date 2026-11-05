# Module 33 — Multi-Tier Emergency Controls & Kill Switches

## 1. Architectural Strategy
To satisfy enterprise reliability, risk compliance, and immediate blast-radius containment, Module 33 implements three discrete tiers of emergency intervention:

```mermaid
flowchart TD
    subgraph Tier1["Tier 1: Global Automation Kill Switch"]
        T1["Target: GLOBAL<br/>Stops all event processing across all companies"]
    end

    subgraph Tier2["Tier 2: Action-Type Safety Controls"]
        T2["Target: ACTION_TYPE (e.g. SEND_EMAIL)<br/>Executions for this action are marked BLOCKED"]
    end

    subgraph Tier3["Tier 3: Workflow-Specific Pause"]
        T3["Target: WORKFLOW (ID)<br/>Individual workflow skipped without halting others"]
    end

    Tier1 --> Tier2 --> Tier3
```

## 2. Emergency Control Tiers

### Tier 1: Global Automation Kill Switch
- **Scope:** Platform-wide.
- **Activation Target:** `GLOBAL`
- **Behavior:** `EventProcessorImpl.processPendingEvents()` and `processRetryableExecutions()` check `isGlobalKillSwitchActive()`. If active, processing immediately aborts and returns `0`.
- **Use Case:** Global infrastructure outage, notification spam incident, or database saturation.

### Tier 2: Action-Type Safety Controls
- **Scope:** Targeted per action category (`CREATE_NOTIFICATION`, `SEND_EMAIL`, `ASSIGN_TASK`, etc.).
- **Activation Target:** `ActionType.name()`
- **Behavior:** When an action type is disabled, `EventProcessorImpl` creates/updates `AutomationExecution` with status `BLOCKED` and reason `Action type ... is disabled by emergency kill switch`. The execution does not run and is not placed in the retry loop.
- **Use Case:** Third-party email vendor outage or downstream webhook failure, allowing other automations (e.g., status updates) to proceed unimpeded.

### Tier 3: Workflow-Specific Pause
- **Scope:** Individual automation rule.
- **Activation Target:** `rule.id`
- **Behavior:** Marked `PAUSED` in `automation_rules` and recorded in `workflow_kill_switches`. The rule is skipped during event evaluation.
- **Use Case:** Misconfigured condition causing unintended triggering on a single workflow.

## 3. Immediate State Propagation
State is persisted in `workflow_kill_switches` with transactional consistency. Every lookup queries the active flag, ensuring changes take effect immediately across all background worker threads and clustered application nodes.

