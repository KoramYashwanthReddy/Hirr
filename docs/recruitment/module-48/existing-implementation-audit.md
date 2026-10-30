# Existing Implementation Audit — Candidate Transparency & Application Lifecycles

## 1. Context & Scope
Prior to Module 48, candidate application viewing in HirrApp had several limitations:
1. **Minimal Modal View**: Clicking "View Details" on the candidate application list opened a generic, unstyled dialog displaying raw database columns (e.g., `work_authorization: Yes`) with no visual hierarchy, progression guidance, or timeline context.
2. **Opaque Recruitment Black Box**: Candidates had no visibility into recruitment milestones, review SLAs, expected response timeframes, or next steps once their application moved beyond `APPLIED`.
3. **Absence of Response Commitments**: Hiring organizations lacked a structured, auditable mechanism to provide candidates with transparent response deadlines, leading to candidate anxiety and disengagement.
4. **Data Leakage Risks**: Internal scorecards and reviewer ratings were stored alongside applications, posing a security risk if exposed directly without an explicit confidentiality isolation layer.

## 2. Baseline Architecture
- **Canonical Application Entity**: `com.hyrrapp.modules.application.entity.JobApplication` maintains the authoritative `status` (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`).
- **Audit Trails**: `ApplicationStatusHistory` records transitions, timestamps, and authorized actors.
- **Evaluations**: `CandidateEvaluation` contains reviewer ratings, scores, and private notes marked `is_confidential = true`.
- **Recruiter Security**: `ApplicationRecruiterAuthorization` enforces authoritative tenant checks across companies and roles.

## 3. Deficiencies Addressed in Module 48
| Area | Pre-Module 48 State | Module 48 Resolution |
| :--- | :--- | :--- |
| **Candidate UI** | Basic modal with unformatted key-value pairs | Comprehensive sliding drawer with rich cards & matching dedicated detail page |
| **Status Communication** | Raw enum strings (`SCREENING`) | Human-readable explanation and next expected steps for all 8 canonical statuses |
| **Response Timelines** | No SLA or deadline tracking | `ApplicationResponseCommitment` model with `UPCOMING`, `MET`, `OVERDUE`, `REVISED` |
| **Status Decoupling** | N/A | Overdue commitments never mutate canonical status; neutral candidate indicator rendered |
| **Recruitment Journey** | Hidden internal logs | Clean chronological timeline strictly filtering internal scorecards & notes |

