# Module 35 — Configuration Governance & Version Control Architecture

## 1. Overview
Production configuration drifts and uncontrolled hotfixes represent a primary cause of microservices outages. Module 35 implements strict configuration governance, version control, peer review workflows, and instant rollback capabilities.

---

## 2. Configuration Change Lifecycle

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Propose Configuration Change
    DRAFT --> PENDING_APPROVAL: Submit for Review
    PENDING_APPROVAL --> APPROVED: Peer Reviewer Approves (SoD Enforced)
    PENDING_APPROVAL --> REJECTED: Peer Reviewer Rejects (With Reason)
    APPROVED --> PUBLISHED: Operator Publishes to Live Platform
    PUBLISHED --> ROLLED_BACK: Rollback Initiated (Generates new Version)
    ROLLED_BACK --> [*]
```

### State Definitions:
- **`DRAFT`**: Configuration proposal created by an administrator. Allows offline editing.
- **`PENDING_APPROVAL`**: Submitted for formal review. Locked against inline edits.
- **`APPROVED`**: Reviewed and authorized by an independent administrator.
- **`REJECTED`**: Denied by peer reviewer. Preserves rejection reason in audit history.
- **`PUBLISHED`**: Applied to active platform configuration.
- **`ROLLED_BACK`**: Superseded by a subsequent rollback transaction.

---

## 3. Rollback Semantics & Version Invariance
To avoid destructive database mutations or loss of historical auditability, rollback does NOT delete or overwrite existing records. Instead, it generates a new version record:
1. Validates target rollback version exists in the history table.
2. Creates a new record with `version = currentMaxVersion + 1`.
3. Copies `targetVersion.proposedValue` into `newVersion.proposedValue`.
4. Sets status to `PUBLISHED` immediately, referencing the previous target version in the justification audit.
5. Emits `[CONFIG-ROLLBACK]` telemetry to observability and audit loggers.

