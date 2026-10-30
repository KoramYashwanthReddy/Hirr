# Module 24 — Decision Eligibility & Validation Rules

## 1. Authoritative Eligibility Engine

Before any decision draft is saved, submitted, approved, or superseded, `HiringDecisionEngine.evaluateEligibility(companyId, applicationId, username)` executes a multi-factor rule analysis.

Eligibility evaluations are executed synchronously on read requests (to populate UI warnings and blockers) and re-verified atomically on state-changing operations to prevent race conditions.

---

## 2. Validation Criteria & Rule Specification

### 2.1 Tenant Isolation & Application Existence
- **Rule**: The targeted `JobApplication` must exist and its `company_id` must match the caller's active company membership.
- **Enforcement**: Throws `ResourceNotFoundException` if the application ID does not exist, or `UnauthorizedException` if accessed cross-tenant.

### 2.2 Terminal State Immutability
- **Rule**: If an application has reached a terminal state (`HIRED`, `REJECTED`, `WITHDRAWN`), no new hiring decision, draft, or approval is permitted.
- **Enforcement**: Emits a critical blocking reason: `"Application is in immutable terminal state: {status}"`. Any attempt to mutate throws `BadRequestException`.

### 2.3 Stage Compatibility
- **Rule**: Advancement to offer requires the candidate application to be in an active recruitment stage:
  - Recommended stage: `INTERVIEW` (or `SHORTLISTED`).
  - If the application is in `APPLIED` or `SCREENING`, a warning is generated advising that the candidate has not completed interview evaluation.

### 2.4 Module 23 Evaluation Completeness
- **Rule**: When an application is in `INTERVIEW` stage, all scheduled interview rounds must have submitted evaluations.
- **Validation**:
  - The engine queries `InterviewRepository.findByCompanyIdAndApplicationId(companyId, applicationId)`.
  - For each interview, it invokes `InterviewEvaluationEngine.getEvaluationSummaryForHiringDecision(interviewId, userId)`.
  - If `summary.getIsComplete()` is false, the engine captures the missing count (e.g. `1/2 submitted`) and logs an evaluation warning.
  - Computes the normalized aggregate score across rounds and retrieves the consensus recommendation.

### 2.5 Active Decision Conflicts & Uniqueness
- **Rule**: Only one active, non-superseded hiring decision can exist for a given candidate application at any time.
- **Validation**:
  - If an active decision is in `PENDING_APPROVAL`, new direct submissions are blocked with `BadRequestException` advising the user to supersede the decision or wait for the approver.
  - If an active decision is already `APPROVED`, new direct submissions are blocked, requiring formal supersession.

---

## 3. Eligibility Response Structure

The endpoint `GET /api/v1/recruitment/decisions/eligibility?applicationId={id}` returns:

```json
{
  "success": true,
  "message": "Hiring decision eligibility evaluated successfully",
  "data": {
    "applicationId": 200,
    "companyId": 100,
    "currentStatus": "INTERVIEW",
    "isEligible": true,
    "blockingReasons": [],
    "warnings": [
      "Interview round 'System Architecture' evaluations are incomplete (1/2 submitted)."
    ],
    "evaluationsComplete": false,
    "completedInterviewCount": 1,
    "totalInterviewCount": 2,
    "aggregateEvaluationScore": 4.50,
    "consensusRecommendation": "STRONG_HIRE",
    "existingActiveDecision": false,
    "activeDecisionId": null,
    "activeDecisionStatus": null,
    "requiresApproval": true,
    "permittedActions": ["DRAFT", "SUBMIT"]
  }
}
```

