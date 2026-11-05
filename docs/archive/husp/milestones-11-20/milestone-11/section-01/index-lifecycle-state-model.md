# MODULE 11: INDEX LIFECYCLE STATE MODEL

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 11 — Multi-Tenant Search Index Design and Lifecycle Management  
**Date**: November 2026  

---

## 1. Executive Summary

This standard formalizes the lifecycle states, valid state transitions, read/write permissions, and operational constraints governing HUSP managed search indices.

---

## 2. Lifecycle State Definitions

| State | Meaning & Operational Context | Reads Permitted | Writes Permitted |
| :--- | :--- | :--- | :--- |
| `PLANNED` | Index definition registered in `CanonicalIndexRegistry`; not yet provisioned on the cluster. | No | No |
| `PROVISIONING` | Index creation, setting validation, mapping registration, or alias binding in flight. | No | No |
| `ACTIVE` | Fully operational index handling production read and write traffic. | **Yes** | **Yes** |
| `DEGRADED` | Warning condition (e.g. unassigned replica, rebalancing, or cluster yellow status). | **Yes** | **Yes** |
| `MIGRATING` | Ingestion dual-writing or background backfill in progress to a new index generation. | **Yes** | **Yes** |
| `READ_ONLY` | Writes blocked for maintenance, snapshots, or compliance hold. Reads permitted. | **Yes** | No |
| `RETIRING` | Traffic draining; aliases removed or shifted to successor index generation. | **Yes** | No |
| `RETIRED` | Decommissioned generation; retained for retention compliance or rollback safety. | No | No |
| `FAILED` | Index creation or cluster communication failure. Requires administrative triage. | No | No |

---

## 3. Transition State Machine Diagram

```mermaid
stateDiagram-v2
    [*] --> PLANNED: Register Family
    PLANNED --> PROVISIONING: Trigger Provisioning
    PLANNED --> FAILED: Invalid Schema / Config
    PROVISIONING --> ACTIVE: Creation & Alias Success
    PROVISIONING --> FAILED: Cluster / Network Error
    ACTIVE --> DEGRADED: Health Warning / Cluster Yellow
    DEGRADED --> ACTIVE: Rebalanced / Cluster Green
    ACTIVE --> MIGRATING: Backfill to Successor v(n+1)
    MIGRATING --> ACTIVE: Migration Cancelled
    MIGRATING --> RETIRING: Migration Complete / Traffic Drained
    ACTIVE --> READ_ONLY: Maintenance / Lock
    READ_ONLY --> ACTIVE: Maintenance Completed
    ACTIVE --> RETIRING: Successor Promoted
    RETIRING --> RETIRED: Retention Period Expired
    RETIRING --> ACTIVE: Rollback Successor
    RETIRED --> PLANNED: Re-plan Generation
    FAILED --> PROVISIONING: Retry Provisioning
    FAILED --> PLANNED: Reset Configuration
```

---

## 4. State Machine Transition Validation Rules

The transition rules are programmatically enforced by `IndexLifecycleState.canTransitionTo(target)`:
1. **Self-Transitions**: Idempotent transitions (`s.canTransitionTo(s)`) are always valid.
2. **Illegal Skips Blocked**:
   * Direct transitions from `PLANNED` $\rightarrow$ `ACTIVE` (bypassing `PROVISIONING`) are strictly forbidden.
   * Direct transitions from `RETIRED` $\rightarrow$ `ACTIVE` are barred (must re-enter via `PLANNED`).
3. **Audit Trail**: Every state transition in `CanonicalIndexRegistry` logs an explicit audit trail with timestamp, operator or system initiator, and justification string.

