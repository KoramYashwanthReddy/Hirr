# Module 18 — Workflow Definition & Validation Report

## 1. Scope & Objective

This document defines the recruitment workflow definition data models, rules catalog, trigger conditions, and validation semantics enforced by Module 18.

---

## 2. Deterministic Recruitment Workflow Catalog

| Rule Key | Rule Name | Trigger Event | Trigger Precondition | Automated Action | Target Lifecycle State |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `RULE_AUTO_SCREEN_ON_APPLY` | Auto-Screen on Submission | `APPLICATION_SUBMITTED` | Application status is `APPLIED` | Advance to `SCREENING` via Module 14; assign initial screening task | `SCREENING` |
| `RULE_AUTO_ADVANCE_QUALIFIED` | Auto-Advance Qualified | `SCREENING_EVALUATED` | Screening outcome is `PASS` & `isQualified == true` | Advance to `SHORTLISTED` via Module 14; create `INTERVIEW_EVALUATION` task | `SHORTLISTED` |
| `RULE_AUTO_REJECT_DISQUALIFIED` | Auto-Reject Disqualified | `SCREENING_EVALUATED` | Screening outcome is `FAIL` (failed knockout criteria or sub-passing score) | Transition to `REJECTED` via Module 14; record reason note | `REJECTED` |
| `RULE_ESCALATE_NEEDS_REVIEW` | Escalate Ambiguous Screening | `SCREENING_EVALUATED` | Screening outcome is `NEEDS_REVIEW` or score within tolerance band | Retain current status; spawn `SECOND_OPINION` task to Hiring Manager | Unchanged |

---

## 3. Workflow Rule Data Model

The catalog representation is surfaced to clients through `RecruitmentWorkflowRuleDto`:

```json
{
  "ruleKey": "RULE_AUTO_ADVANCE_QUALIFIED",
  "name": "Auto-Advance Qualified Screening Candidates",
  "triggerEvent": "SCREENING_EVALUATED",
  "conditionSummary": "When screening overallResult is PASS and totalScore >= passingScore",
  "actions": [
    "Transition status to SHORTLISTED via Lifecycle Engine",
    "Create interview evaluation task"
  ],
  "active": true
}
```

---

## 4. Precondition Validation Rules

1. **Tenant Consistency**: The application specified in `applicationId` must belong to the caller's company (`targetCompanyId.equals(application.getCompanyId())`). If mismatch occurs, request is rejected with `UnauthorizedException` (HTTP 403).
2. **Current State Validation**:
   - `APPLICATION_SUBMITTED`: Only transitions if application is currently in `APPLIED` status. If already past `APPLIED`, state is preserved.
   - `SCREENING_EVALUATED`: Evaluated only if application is in `APPLIED` or `SCREENING` status. If application is terminal (`REJECTED`, `WITHDRAWN`, `HIRED`), transitions are disallowed.
3. **Role Authorization**: Execution requires valid company membership and recruiter/admin privileges (`UPDATE_JOB` or recruitment governance permissions).
4. **Assignee Verification**: If an automated task assignment is configured, the target assignee ID must exist as a registered active user in the system.

