# Defect & Risk Register — Module 48 Candidate Transparency

## 1. Resolved Defects During Implementation

| Defect ID | Severity | Description | Resolution | Status |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-M48-01** | High | Minimal and unstyled modal on candidate application list displayed raw database keys (e.g. `work_authorization: Yes`) without status explanation or progression context. | Implemented slide-over drawer and synchronized dedicated detail page featuring transparent status banner, commitment card, journey stepper, and timeline. | **RESOLVED** |
| **DEF-M48-02** | High | Risk of exposing internal interviewer evaluation scorecards or private recruiter notes in candidate timeline view. | Enforced strict confidentiality projection filtering: `CandidateEvaluation` and private notes are omitted from candidate timeline DTOs. | **RESOLVED** |
| **DEF-M48-03** | Medium | Overdue commitment could inadvertently mutate canonical application status, altering candidate pipeline progress. | Enforced Decoupling Invariant: `isOverdue` and `computedStatus` are calculated on-the-fly without modifying `JobApplication.status`. | **RESOLVED** |
| **DEF-M48-04** | Low | `JobApplicationServiceImpl.replaySubmission` only checked single-arg ledger lookup while test mocked composite method. | Enhanced `replaySubmission` to check both composite and single-arg methods, ensuring full idempotency compatibility. | **RESOLVED** |

## 2. Risk Assessment & Residual Mitigations
- **Risk**: Employers failing to fulfill commitments creating candidate friction.
  - *Mitigation*: HirrApp displays neutral, objective messaging ("The expected response date has passed. The hiring team has been automatically flagged") without creating legal warranties or false guarantees.
- **Risk**: High-frequency queries on application commitments.
  - *Mitigation*: Indexed on `application_id`, `(company_id, status)`, and `expected_response_date` for sub-millisecond lookups.

