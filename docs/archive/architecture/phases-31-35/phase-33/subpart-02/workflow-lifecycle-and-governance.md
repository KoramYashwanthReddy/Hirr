# Module 33 — Workflow Lifecycle, Versioning & Change Governance

## 1. Lifecycle State Machine
Every automation rule progresses through a formal enterprise state machine (`WorkflowLifecycleStatus`):

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Create Workflow (v1)
    DRAFT --> VALIDATING: Validate Definition
    VALIDATING --> DRAFT: Validation Failed
    VALIDATING --> READY_FOR_APPROVAL: Submit for Review
    DRAFT --> READY_FOR_APPROVAL: Direct Submit
    READY_FOR_APPROVAL --> APPROVED: Reviewer Approves
    READY_FOR_APPROVAL --> DRAFT: Rejected / Needs Edit
    APPROVED --> PUBLISHED: Publish (Active, vN)
    PUBLISHED --> PAUSED: Emergency Pause
    PAUSED --> PUBLISHED: Resume
    PAUSED --> DRAFT: Edit (Version Bumps to vN+1)
    PUBLISHED --> RETIRED: Deprecate
    PAUSED --> RETIRED: Deprecate
    RETIRED --> [*]: Terminal State
```

## 2. State Invariants
- **`DRAFT`:** Rule is being authored or revised. Cannot execute in production (`isExecutable() = false`, `enabled = false`).
- **`VALIDATING`:** Syntactic and semantic verification of condition DSL and action configuration.
- **`READY_FOR_APPROVAL`:** Frozen for peer/compliance review.
- **`APPROVED`:** Approved by authorized reviewer (`approvedBy` and `approvedAt` recorded).
- **`PUBLISHED`:** Fully active and executing (`enabled = true`, `status = ACTIVE`).
- **`PAUSED`:** Temporarily suspended (`enabled = false`, `status = PAUSED`).
- **`RETIRED`:** Terminal state; permanently archived (`status = ARCHIVED`).

## 3. Immutability & Version Revision
1. **Active Rule Protection:** Direct updates (`PUT /api/v1/workflows/{id}`) to an active/published workflow are rejected with `400 Bad Request` ("Active workflows are immutable; pause before editing").
2. **Version Increments:** When a paused or draft workflow is updated, its `workflowVersion` is incremented (`workflowVersion + 1`), and it resets to `DRAFT` status, requiring validation before re-publication.

