# Module 24 — Decision Domain Model & State Machine

## 1. Domain Entities & Relations

The hiring decision domain centers around two relational entities: `HiringDecision` (the aggregate root representing the formal decision record) and `HiringDecisionAction` (the immutable audit ledger recording each workflow event).

### 1.1 `HiringDecision` Entity

Located at: `com.hyrrapp.modules.recruitment.entity.HiringDecision`
Database Table: `hiring_decisions`

| Field | Type | Description |
|---|---|---|
| `id` | `Long` (PK) | Unique synthetic identifier for the decision record. |
| `applicationId` | `Long` (FK) | Reference to the canonical `JobApplication` (Module 14). |
| `jobId` | `Long` (FK) | Reference to the associated `JobPosting`. |
| `companyId` | `Long` (FK) | Tenant company boundary identifier. |
| `decisionMakerId` | `Long` (FK) | Authenticated principal ID of the decision submitter. |
| `decisionMakerName` | `String` | Display name of the decision maker. |
| `decision` | `HiringDecisionStatus` | Business outcome (`PENDING_REVIEW`, `ADDITIONAL_REVIEW_REQUIRED`, `APPROVED`, `REJECTED`, `ON_HOLD`, `WITHDRAWN`). |
| `workflowStatus` | `HiringDecisionWorkflowStatus` | Workflow lifecycle state (`DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED`, `RETURNED_FOR_REVISION`, `SUPERSEDED`, `CANCELLED`). |
| `decisionType` | `HiringDecisionType` | Intent classification (`HIRE`, `REJECT`, `HOLD`, `ADVANCE_ROUND`). |
| `recommendation` | `String` | Formulated recommendation statement. |
| `rationale` | `String` (2000 chars) | Detailed business and technical rationale. |
| `notes` | `TEXT` | Internal collaborative notes. |
| `requiresApproval` | `Boolean` | Flag indicating whether executive sign-off is mandated. |
| `approvalStatus` | `ApprovalStatus` | Formal approval status (`NOT_REQUIRED`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED`). |
| `approverId` | `Long` (FK) | User ID of the executive approver. |
| `approverName` | `String` | Display name of the executive approver. |
| `approvalNotes` | `String` (1000 chars) | Notes/justification supplied by the approver. |
| `approvedAt` | `LocalDateTime` | Timestamp of executive approval. |
| `decidedAt` | `LocalDateTime` | Effective timestamp of the final decision. |
| `isOverride` | `Boolean` | Flag indicating executive override. |
| `overrideReason` | `String` | Documented reason for executive override. |
| `originalDecision` | `String` | Prior decision string preserved before override. |
| `overrideActorId` | `Long` (FK) | Identity of executive performing override. |
| `submittedAt` | `LocalDateTime` | Timestamp when draft was formally submitted. |
| `submittedByUserId` | `Long` (FK) | User ID who submitted the proposal. |
| `isSuperseded` | `Boolean` | Boolean flag indicating whether this decision has been replaced. |
| `supersededById` | `Long` (FK) | Pointer to the newer decision record that superseded this one. |
| `supersededDecisionId`| `Long` (FK) | Pointer to the historical decision record this one replaced. |
| `recommendedSalary` | `BigDecimal` | Proposed base compensation for Module 25 offer generation. |
| `recommendedCurrency` | `String` (10 chars)| ISO currency code (e.g. `USD`, `INR`, `EUR`). |
| `recommendedTitle` | `String` (150 chars)| Proposed job title for the offer. |
| `evidenceSummary` | `TEXT` | JSON snapshot of Module 23 evaluation summaries. |
| `aggregateEvaluationScore` | `BigDecimal` | Aggregated numerical score across interview rounds. |
| `consensusRecommendation` | `String` | Module 23 panel consensus (e.g. `STRONG_HIRE`, `HIRE`). |
| `version` | `Long` | Optimistic concurrency control lock. |
| `createdAt` / `updatedAt` | `LocalDateTime` | Standard audit timestamps. |

---

### 1.2 `HiringDecisionAction` Entity

Located at: `com.hyrrapp.modules.recruitment.entity.HiringDecisionAction`
Database Table: `hiring_decision_actions`

Every workflow transition generates an immutable action row:
- `decisionId`: Associated hiring decision.
- `actionType`: `DRAFT_CREATED`, `SUBMITTED`, `APPROVED`, `REJECTED`, `RETURNED_FOR_REVISION`, `SUPERSEDED`, `OVERRIDDEN`, `LIFECYCLE_TRANSITION_APPLIED`.
- `actorId`, `actorName`, `actorEmail`, `actorRole`: Authoritative identity of the actor.
- `previousStatus`, `newStatus`: State progression.
- `notes`: Justification or feedback provided during the action.
- `createdAt`: Immutable event timestamp.

---

## 2. Decision Workflow State Machine

The hiring decision state machine enforces deterministic lifecycle transitions:

```mermaid
stateDiagram-v2
    [*] --> DRAFT: saveDraft()
    [*] --> PENDING_APPROVAL: submitDecision() [requiresApproval=true]
    [*] --> APPROVED: submitDecision() [auto-approved by Owner/Admin]
    
    DRAFT --> PENDING_APPROVAL: submitDecision()
    DRAFT --> DRAFT: saveDraft() [update draft]
    DRAFT --> CANCELLED: cancelDraft()
    
    PENDING_APPROVAL --> APPROVED: approveDecision()
    PENDING_APPROVAL --> REJECTED: rejectDecisionRequest()
    PENDING_APPROVAL --> RETURNED_FOR_REVISION: returnForRevision()
    PENDING_APPROVAL --> SUPERSEDED: supersedeDecision()
    
    RETURNED_FOR_REVISION --> PENDING_APPROVAL: submitDecision() [resubmitted]
    RETURNED_FOR_REVISION --> SUPERSEDED: supersedeDecision()
    
    APPROVED --> SUPERSEDED: supersedeDecision() [revised offer terms]
    APPROVED --> APPROVED: overrideDecision() [executive override]
    REJECTED --> APPROVED: overrideDecision() [executive override]
```

### Transition Invariants
1. **DRAFT**:
   - Application status remains unmodified.
   - May be updated repeatedly by authorized recruiters or hiring managers.
2. **PENDING_APPROVAL**:
   - Prevents duplicate submissions on the same application.
   - Requires executive sign-off from `ROLE_COMPANY_OWNER` or `ROLE_COMPANY_ADMIN`.
   - Separation of duties: submitter cannot approve their own decision.
3. **APPROVED**:
   - Triggers atomic canonical transition via Module 14 (`ApplicationStatus.OFFER` or `REJECTED`).
   - Locks the decision record against in-place edits.
4. **REJECTED**:
   - Rejects the decision proposal without automatically rejecting the candidate application.
5. **RETURNED_FOR_REVISION**:
   - Requires explicit guidance from the approver.
   - Submitter can adjust terms and resubmit or supersede.
6. **SUPERSEDED**:
   - Historical decision is permanently flagged `is_superseded = TRUE`.
   - Links forward (`superseded_by_id`) and backward (`superseded_decision_id`).

