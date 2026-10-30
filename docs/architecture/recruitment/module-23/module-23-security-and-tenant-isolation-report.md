# Module 23: Security, Privacy & Multi-Tenant Isolation Report

## 1. Executive Summary

Evaluation scorecards, interview ratings, and interviewer written notes represent high-sensitivity employment information. Compromising this data creates severe business, candidate-trust, and legal vulnerabilities:
1. **Candidate Leakage**: Candidates must never be able to inspect internal evaluations, interviewer comments, or peer recommendations through candidate portal APIs.
2. **Peer Anchoring & Evaluation Bias**: Panelists who see their colleagues' scores before submitting their own evaluation exhibit conformity bias.
3. **Multi-Tenant Exposure**: Reviewers or recruiters from Company A must never view or submit scorecards for interviews in Company B.
4. **Unauthorized Tampering**: An interviewer or unauthorized recruiter must not be able to silently alter previously submitted evaluations.

---

## 2. Threat Modeling & Mitigation Analysis

| Threat Scenario | Risk Level | Mitigation Mechanism | Verification Test Evidence |
|:---|:---:|:---|:---|
| **Candidate Accessing Internal Scorecard** | Critical | Controller & Service boundary check: `user.getRole() == Role.USER` throws HTTP 403 Forbidden. | `candidate_ForbiddenFromAccessingEvaluations` |
| **Unassigned Reviewer Submitting Feedback** | High | Validation against `interview_assignments` and canonical interviewer ID; unassigned users blocked with HTTP 403 Forbidden. | Verified in service layer authorization checks. |
| **Peer Conformity Bias (`REC-006`)** | High | Blind review filter: `getEvaluationsForInterview` and `getEvaluationSummaryForHiringDecision` mask all peer scores until the interviewer's own scorecard is `SUBMITTED`. | `blindReview_UnsubmittedInterviewer_CannotSeePeerEvaluations` & `blindReview_SubmittedInterviewer_CanSeePeerEvaluations` |
| **Cross-Tenant Data Bleed** | Critical | Strict company membership verification against `interview.companyId` and `user.getCompanyMembers()`. Cross-tenant requests raise HTTP 403 Forbidden. | `tenantIsolation_CrossCompanyAccessDenied` |
| **Silent Mutation of Historical Evaluations** | High | Immutability lock (`is_locked = TRUE`). Post-submission alterations require formal audited reopening, which archives a snapshot in `interview_evaluation_history` and increments `version`. | `reopenEvaluation_ByRecruiter_Success` & `reopenEvaluation_ByInterviewer_Denied` |
| **Duplicate Scorecard Submissions** | Medium | Idempotency guard and `DuplicateResourceException` on locked evaluations. | `submitEvaluation_Duplicate_Throws` |

---

## 3. Reviewer Attribution & Provenance

Reviewer identity is derived exclusively from `SecurityContextHolder.getContext().getAuthentication().getPrincipal()` (`UserPrincipal`).
The application rejects any attempt by a client to forge an interviewer ID in request payloads. The authenticated principal's ID is the sole authority for assigning `interviewer_id` on `InterviewEvaluation`.

