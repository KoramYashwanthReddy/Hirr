# Module 52 — Security, Authorization & Confidentiality Report

## 1. Candidate Confidentiality Architecture

Interview preparation involves deeply private information:
- Notes on salary bargaining goals and lowest acceptable offers.
- Frank self-reflections on technical weaknesses, mistakes, or mock interview hesitations.
- Strategic questions planned for interviewers and observations about company culture.

If this data leaked to an interviewer or recruiter, it would damage candidate trust and compromise candidate bargaining posture.

### Security Defenses:
1. **Isolated Persistence**: Preparation tables (`candidate_interview_prep_plans`, `candidate_interview_prep_checklist_items`, `candidate_interview_practice_sessions`, `candidate_interview_private_notes`) are isolated and never joined into recruiter ATS queries, candidate scorecard pipelines, or interviewer review screens.
2. **Strict Identity Derivation**: Candidate identity is always resolved from `@AuthenticationPrincipal UserPrincipal principal`. Client-supplied candidate IDs are never accepted.
3. **Cross-Candidate Ownership Verification**:
   - Accessing a plan requires `findByIdAndCandidateUserId(planId, candidate.getId())`.
   - Accessing a checklist item requires `findByIdAndCandidateUserId(itemId, candidate.getId())`.
   - Accessing a note requires `findByIdAndCandidateUserId(noteId, candidate.getId())`.
   - Any attempt to access another user's record throws `ResourceNotFoundException` or `AccessDeniedException`.
4. **Foreign Resource Association Rejection**:
   - Linking a preparation plan to an application requires verifying `app.getUser().getId().equals(candidate.getId())`.
   - Linking to an interview requires verifying `interview.getApplication().getUser().getId().equals(candidate.getId())`.
   - Violations result in an immediate `AccessDeniedException` (HTTP 403 Forbidden).

---

## 2. Insecure Direct Object Reference (IDOR) Verification

Automated security tests in `CandidateInterviewPrepTest` confirm:
- `shouldRejectCreatingPlanForForeignApplication`: Candidate A cannot attach a prep plan to Candidate B's application.
- `shouldRejectUpdatingForeignChecklistItem`: Candidate A cannot view, complete, or delete Candidate B's checklist items.
- `shouldRejectModifyingForeignNote`: Candidate A cannot edit or delete Candidate B's private notes.

---

## 3. Subscription & Rate Limiting Guardrails

- Free plan candidates are restricted to 10 active preparation plans.
- Resource bookmarking is gated to Pro and Premium subscribers.
- Title and note content lengths are validated using Bean Validation (`@Size` annotations) to prevent buffer overflows or memory exhaustion.

