# Module 23: Evaluation Authorization, Privacy & Blind Review Controls

## 1. Executive Summary

Interview evaluation data constitutes highly confidential personnel and employment information. Exposing unblinded peer scorecards prematurely induces conformity bias in interview panels; exposing internal evaluation scorecards or private interviewer notes to candidates creates severe legal, compliance, and privacy risks.

Module 23 enforces multi-layered authorization, tenant isolation, role-based visibility, and the authoritative **`REC-006` Blind Review Isolation** policy.

---

## 2. Threat Modeling & Access Control Grid

| Actor / Role | Scorecard Definition | Draft Feedback | Submitted Own Feedback | Peer Evaluations | Aggregate Summary |
|:---|:---:|:---:|:---:|:---:|:---:|
| **Candidate (`ROLE_USER`)** | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) |
| **Unassigned Interviewer** | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) |
| **Assigned Interviewer (Before Submit)**| View Published | Read / Write Own | N/A | ❌ **BLINDED** (Hidden) | ❌ **BLINDED** (Hidden) |
| **Assigned Interviewer (After Submit)** | View Published | N/A (Locked) | Read-Only Own | ✅ Visible | ✅ Visible |
| **Recruiter / Hiring Manager** | Manage / View | ❌ Private to Author | Read-Only | ✅ Visible | ✅ Visible |
| **Company Admin / Owner** | Full Access | ❌ Private to Author | Read-Only | ✅ Visible | ✅ Visible (Can Reopen) |
| **Cross-Company Tenant** | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) | ❌ Forbidden (403) |

---

## 3. REC-006 Blind Review Isolation Implementation

Under `REC-006`, interview panel members must evaluate candidates independently without anchoring on peer opinions or committee summaries before submitting their own evaluation.

### Implementation in `InterviewEvaluationEngineImpl.java`:
```java
// Blind review check for interviewers (REC-006)
if (user.getRole() == Role.INTERVIEWER) {
    Optional<InterviewEvaluation> myEval = interviewEvaluationRepository
            .findByInterviewIdAndInterviewerId(interviewId, user.getId());
    if (myEval.isEmpty() || myEval.get().getStatus() != EvaluationStatus.SUBMITTED) {
        // If interviewer hasn't submitted, only their own draft/evaluation is visible; peer evaluations are blind
        return myEval.map(e -> List.of(mapEvaluationToResponse(e))).orElse(Collections.emptyList());
    }
}
```

Similarly, in `getEvaluationSummaryForHiringDecision`:
If the requesting interviewer has not submitted their scorecard, the committee consensus recommendation and aggregate scores are masked (`completenessStatus = NOT_EVALUATED`, `submittedEvaluations = []`).

---

## 4. Tenant Isolation

All scorecard and evaluation queries validate that the requesting user belongs to the company owning the interview (`interview.getCompanyId()`) via `user.getCompanyMembers()`, or possesses platform superadmin privileges.
Cross-tenant access attempts immediately raise `ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access interview evaluations for this company")`.

