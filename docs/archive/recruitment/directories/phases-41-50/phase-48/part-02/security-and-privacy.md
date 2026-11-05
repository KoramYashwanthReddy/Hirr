# Security, Multi-Tenant Isolation & Privacy Controls

## 1. Candidate Ownership Enforcement
Access to an application's transparency data (`/api/v1/applications/{applicationId}/transparency`) requires strict verification:
1. **Candidate Verification**: The authenticated user's email is matched against `JobApplication.user.email` and `JobApplication.candidateEmailSnapshot`. If matched, candidate-only transparency views are returned.
2. **Access Denial**: If an authenticated candidate attempts to request another candidate's application ID, access is denied immediately with `AccessDeniedException` (HTTP 403 / 404).

## 2. Multi-Tenant Recruiter Authorization
Recruiter management operations (`createCommitment`, `reviseCommitment`, `fulfillCommitment`, `cancelCommitment`) enforce authoritative tenant isolation via `ApplicationRecruiterAuthorization`:
- Resolves the authoritative `companyId` strictly from the application and associated job posting.
- Validates the authenticated actor's membership in the target organization and capability permissions (`MANAGE_COMMITMENTS`).
- Cross-tenant tampering is strictly prevented.

## 3. Strict Scorecard & Evaluation Confidentiality
To eliminate candidate data leakage and psychological pressure:
- `CandidateEvaluation` entities, reviewer ratings, scorecard categories, and private recruiter notes are **never** included in the candidate transparency response.
- Only objective recruitment events (`APPLICATION_SUBMITTED`, `SCREENING_STARTED`, `INTERVIEW_SCHEDULED`, `OFFER_DELIVERED`, `STATUS_CHANGED`) are projected to the candidate timeline.
- The automated verification test suite explicitly verifies that internal notes (e.g. salary negotiation notes, technical debriefs) never appear in any timeline event title or description.

