# Module 20 — Operational Runbook & Troubleshooting Guide

## 1. Operational Overview
The Interview Planning and Interviewer Assignment subsystem manages the critical progression of candidates from application screening into live assessment loops. This runbook details operational procedures, diagnostics, common failure modes, and recovery workflows.

---

## 2. Common Scenarios & Diagnostics

### 2.1 Interview Plan Activation Fails
- **Symptom**: `400 Bad Request: Cannot activate interview plan with zero rounds configured`.
- **Cause**: An operator or recruiter attempted to call `/plans/{id}/activate` before configuring at least one round.
- **Resolution**: Call `POST /plans/{id}/rounds` to configure the necessary interview rounds before issuing the activation request.

### 2.2 Reordering Rounds Rejected
- **Symptom**: `400 Bad Request: Reorder list must contain exactly all current round IDs belonging to this plan`.
- **Cause**: The request body contained an incomplete array, extraneous IDs, or duplicate IDs.
- **Resolution**: Fetch the current rounds via `GET /plans/{id}`, extract the full set of IDs, rearrange the desired order, and submit the complete array.

### 2.3 Candidate Cannot Be Scheduled for Interview
- **Symptom**: `ApplicationNotInInterviewStageException: Cannot plan interview: application is in terminal state REJECTED`.
- **Cause**: Candidate application has already been rejected, withdrawn, or hired.
- **Resolution**: Verify application status. Only applications in `SCREENING`, `SHORTLISTED`, or `INTERVIEW` stages can be scheduled.

### 2.4 Duplicate Interviewer Assignment Error
- **Symptom**: `400 Bad Request: Interviewer is already assigned to this interview`.
- **Cause**: A panel member was selected twice for the same interview session.
- **Resolution**: Check the current panel members via `GET /interviews/{interviewId}/assignments`. Choose a distinct interviewer or update the existing panel member's role.

### 2.5 Cross-Tenant Membership Denial
- **Symptom**: `400 Bad Request: Interviewer does not belong to the target company as an active member`.
- **Cause**: Selected user is not an active member in `CompanyMemberRepository` for the relevant company ID.
- **Resolution**: Verify company member status via company administration. Ensure the member's status is `ACTIVE` and not `INVITED`, `PENDING`, or `SUSPENDED`.

---

## 3. Database Integrity & Maintenance Commands

### 3.1 Inspecting Active Plans for a Company
```sql
SELECT id, company_id, job_id, name, status, created_at
FROM interview_plans
WHERE company_id = :company_id AND status = 'ACTIVE'
ORDER BY created_at DESC;
```

### 3.2 Inspecting Configured Rounds in an Interview Plan
```sql
SELECT id, plan_id, sequence_order, round_name, round_type, expected_duration_minutes, is_required
FROM interview_plan_rounds
WHERE plan_id = :plan_id
ORDER BY sequence_order ASC;
```

### 3.3 Inspecting Active Interview Assignments
```sql
SELECT ia.id, ia.interview_id, ia.interviewer_id, u.first_name, u.last_name, u.email, ia.role, ia.status, ia.reassignment_reason
FROM interview_assignments ia
JOIN users u ON ia.interviewer_id = u.id
WHERE ia.interview_id = :interview_id
ORDER BY ia.created_at ASC;
```

