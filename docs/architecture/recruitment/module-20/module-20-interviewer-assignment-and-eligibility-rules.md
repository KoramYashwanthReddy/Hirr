# Module 20 — Interviewer Assignment & Eligibility Rules

## 1. Interviewer Assignment Architecture
Enterprise recruitment processes often involve multi-member interview panels with distinct evaluation responsibilities. Prior to Module 20, HirrApp stored interviewers primarily as flat string names, emails, or unstructured JSON strings.

Module 20 introduces `InterviewAssignment`, providing first-class relational modeling for panel management.

---

## 2. Interviewer Eligibility Rules

Before a user can be assigned as an interviewer to any interview round:
1. **User Existence & Status**:
   - The user must exist in the database.
   - `user.active` must be `true`.
   - `user.deleted` must be `false`.
   - Inactive or soft-deleted accounts are rejected with `BadRequestException`.
2. **Tenant Membership Verification**:
   - The user must have an active membership in the target company:
     `CompanyMember.company.id == companyId` AND `CompanyMember.status == CompanyMemberStatus.ACTIVE`.
   - Users belonging to another employer or with pending/suspended status cannot be assigned to interviews of that company.
3. **Hardware-Enforced Duplicate Prevention**:
   - An interviewer cannot be assigned more than once to the same interview instance.
   - Enforced by service logic (`existsByInterviewIdAndInterviewerId`) and database unique constraint (`uq_interview_assignment (interview_id, interviewer_id)`).

---

## 3. Assignment Roles & Primary Interviewer Synchronization

### 3.1 Role Taxonomy
- `LEAD`: Responsible for coordinating the interview, synthesizing panel feedback, and ensuring all core competencies are evaluated.
- `PANEL_MEMBER`: Standard co-evaluator contributing observations and scores.
- `TECHNICAL_EVALUATOR`: Focuses specifically on technical depth, code quality, and problem-solving.
- `HIRING_MANAGER`: Assesses team fit, trajectory, and behavioral expectations.
- `OBSERVER`: Junior or training interviewer shadowing the session (non-voting).
- `RECRUITER`: Talent partner overseeing process logistics and candidate experience.

### 3.2 Primary Interviewer Synchronization
To maintain backward compatibility with external calendar integrations and legacy reporting:
- When an interviewer is assigned with the `LEAD` role, or when an interview has no primary interviewer assigned, the engine automatically populates `interview.interviewer = user`, `interview.interviewerName = user.getName()`, and `interview.interviewerEmail = user.getEmail()`.

---

## 4. Reassignment & Handover Protocol

### 4.1 Reassignment Invariants
When an interviewer has a scheduling conflict, illness, or emergency:
- The recruiter invokes `PUT /api/recruitment/interviews/{interviewId}/reassign/{assignmentId}`.
- The request requires `newInterviewerId` and a mandatory `reason` (minimum explanation).
- Preconditions:
  - `newInterviewerId != assignment.interviewerId` (cannot reassign to self).
  - New interviewer must pass all eligibility checks (active user, active company member).
  - New interviewer must not already be on the panel.
- The assignment updates its `interviewer`, records `reassignmentReason`, and logs the change to the system audit trail.

