# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 03 — Experiment Lifecycle & State Machine Management

---

### 1. State Machine Overview

Ranking experiments transition through a rigorous, auditable lifecycle. Every state transition enforces validation rules and records immutable audit log entries:

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Creator initializes experiment
    DRAFT --> VALIDATING : Pre-flight criteria check
    VALIDATING --> READY : Compatibility & math verified
    VALIDATING --> FAILED : Invalid weights or missing dataset
    READY --> APPROVED : Security / Search Architect signs off
    APPROVED --> SCHEDULED : Activation timestamp set
    APPROVED --> RUNNING : Immediate execution start
    SCHEDULED --> RUNNING : Scheduled start reached
    RUNNING --> PAUSED : Operator temporarily halts traffic
    PAUSED --> RUNNING : Traffic resumed
    RUNNING --> COMPLETED : Evaluation finished & success verified
    RUNNING --> ROLLED_BACK : Anomaly detected or operator aborted
    RUNNING --> FAILED : Automated safeguard tripped
    COMPLETED --> [*] : Promoted to production version
    ROLLED_BACK --> [*] : Baseline retained
```

---

### 2. State Definitions & Operational Rules

| State | Allowed Transitions | Invariants & Operational Rules |
| :--- | :--- | :--- |
| **`DRAFT`** | `VALIDATING`, `CANCELLED` | Configuration is being assembled. Traffic allocation is strictly 0%. |
| **`VALIDATING`** | `READY`, `FAILED` | System verifies that baseline and experimental configurations exist, are mathematically valid, and target dataset is loaded. |
| **`READY`** | `APPROVED`, `CANCELLED` | Experiment passed validation and is awaiting authorized administrative sign-off. |
| **`APPROVED`** | `SCHEDULED`, `RUNNING`, `CANCELLED` | SuperAdmin or Chief Search Architect has authorized the experiment. |
| **`SCHEDULED`** | `RUNNING`, `CANCELLED` | Experiment is queued to start at a future date/time. |
| **`RUNNING`** | `PAUSED`, `COMPLETED`, `FAILED`, `ROLLED_BACK` | Live search traffic is split according to assignment strategy and percentage allocation. Real-time telemetry monitored. |
| **`PAUSED`** | `RUNNING`, `CANCELLED`, `ROLLED_BACK` | Live traffic temporarily reverts 100% to baseline while experiment definition remains intact. |
| **`COMPLETED`** | `PROMOTED` | Evaluation completed with `outcome == SUCCEEDED`. Experimental configuration eligible for promotion. |
| **`FAILED`** | `ROLLED_BACK`, `ARCHIVED` | Evaluation failed to satisfy success criteria, or automated safeguard tripped due to latency/NDCG regression. |
| **`ROLLED_BACK`** | `ARCHIVED` | Experiment explicitly terminated with traffic immediately restored to baseline. |

---

### 3. Approval Authority & Role-Based Access Control (RBAC)

Modifying production search ranking configurations requires elevated administrative privileges:
* `ROLE_SUPER_ADMIN` or `ROLE_PLATFORM_ADMIN`: Authorized to create, approve, evaluate, promote, and execute rollbacks.
* `ROLE_SEARCH_ARCHITECT`: Authorized to author draft configurations, configure experiments, run offline benchmarks, and submit configurations for approval.
* Standard Recruiters & Candidates: Zero access to ranking configuration, experiment assignment controls, or internal scoring weights.

