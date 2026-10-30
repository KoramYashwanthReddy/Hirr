# Module 24 — Approval Workflow & Separation of Duties

## 1. Governance & Separation of Duties Architecture

In accordance with enterprise recruitment compliance, **Module 24** strictly enforces separation of duties between recommendation originators and final approvers:

1. **Recommendation Submission**:
   - Authorized roles: `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`.
   - Captures the submitter's identity (`decision_maker_id`) from `UserPrincipal`.

2. **Executive Approval**:
   - Authorized roles: `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN`.
   - Governed by method security annotation: `@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`.

3. **Separation of Duties (Anti-Self-Approval Enforcement)**:
   - If a hiring decision requires approval (`requires_approval = TRUE`), the author of the decision cannot approve their own request.
   - Specifically:
     $$\text{decision.decisionMakerId} == \text{actingUser.id} \implies \text{BadRequestException("Separation of duties violation")}$$
   - Only system-level Super Admins can override this policy for emergency or break-glass scenarios.

---

## 2. Decision Review Workflows

When an executive reviewer evaluates a pending decision request, three distinct actions are available:

```mermaid
flowchart TD
    SUBMIT["Decision Submitted (PENDING_APPROVAL)"]
    REVIEW{"Executive Reviewer Action"}
    
    APPROVE["Approve Decision"]
    REJECT_REQ["Reject Decision Request"]
    RETURN_REV["Return for Revision"]
    
    SUBMIT --> REVIEW
    REVIEW -->|Sign-Off| APPROVE
    REVIEW -->|Decline Proposal| REJECT_REQ
    REVIEW -->|Need More Evidence| RETURN_REV
    
    APPROVE --> OFFER["Module 14 Lifecycle -> OFFER"]
    REJECT_REQ --> KEEP["Application Remains in INTERVIEW"]
    RETURN_REV --> REVISE["Submitter Updates Terms / Supersedes"]
```

### 2.1 Approve (`approveDecision`)
- Validates approver role and separation of duties.
- Transitions decision `workflowStatus` to `APPROVED` and `approvalStatus` to `APPROVED`.
- Records approval notes and timestamp.
- Invokes Module 14 `ApplicationLifecycleEngine.executeTransition` to advance the application to `OFFER` (or `REJECTED` if the agreed outcome is rejection).
- Dispatches approval notification to the decision maker.

### 2.2 Reject Decision Request (`rejectDecisionRequest`)
- Distinct from rejecting the candidate!
- Rejects the specific hiring proposal (e.g. proposed salary exceeds budget, or team agrees candidate is not ready for the proposed seniority).
- Decision `workflowStatus` becomes `REJECTED`.
- The candidate application remains in `INTERVIEW` (or its current status), allowing recruiters to interview other candidates or formulate alternative proposals.

### 2.3 Return for Revision (`returnForRevision`)
- Sends the decision back to the submitter with mandatory instructions in `approvalNotes`.
- Decision `workflowStatus` becomes `RETURNED_FOR_REVISION`.
- Allows the submitter to adjust recommended compensation, collect missing panelist evaluations, or submit a revised proposal.

