# Module 21 — Security & Tenant Isolation Report

## 1. Threat Model & Security Objectives

Interview scheduling touches critical organizational boundaries:
1. **Multi-Tenant Confidentiality**: No company or tenant may discover another company's interview schedules, interviewer working hours, or candidate pipelines.
2. **Horizontal Privilege Escalation Prevention**: Candidates may only access their own confirmed interviews and must not inspect other candidates' schedules or recruiters' notes.
3. **Information Disclosure Prevention**: Conflict detection responses and calendar availability queries must never leak external calendar details, meeting titles, or the identities of other candidates.
4. **Data Integrity & Concurrency**: Malicious or accidental double booking must be mathematically and transactionally prevented.

---

## 2. Multi-Tenant Isolation Controls

Every operation inside `InterviewSchedulingServiceImpl` strictly enforces tenant filtering:

```java
Interview interview = interviewRepository.findByIdAndCompanyId(interviewId, companyId)
        .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));
```

- When an interviewer or recruiter requests schedule actions, the `companyId` is derived from the authenticated caller's security principal (`actor.getCompany().getId()`).
- In conflict detection queries, interviewer assignments and active interviews are verified within the context of the requesting tenant or the shared interviewer user ID.
- Attempts to query or mutate an interview belonging to a different `companyId` return `404 Not Found`, denying the existence of the entity across tenant boundaries.

---

## 3. Role-Based Access Control (RBAC) Matrix

| Endpoint | Method | Permitted Roles | Notes |
| :--- | :--- | :--- | :--- |
| `/api/recruitment/interviews/scheduling/{id}/schedule` | POST | `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN` | Primary scheduling authority |
| `/api/recruitment/interviews/scheduling/{id}/reschedule` | PUT | `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN` | Atomic rescheduling with rollback |
| `/api/recruitment/interviews/scheduling/{id}/cancel` | PUT | `RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN` | Cancellation and slot release |
| `/api/recruitment/interviews/scheduling/conflict-check` | POST | `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `ADMIN`, `SUPER_ADMIN` | Pre-flight validation |
| `/api/recruitment/interviews/scheduling/{id}` | GET | `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `ADMIN`, `SUPER_ADMIN` | Localized detail view |
| `/api/recruitment/interviews/scheduling/available-slots` | POST | `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `ADMIN`, `SUPER_ADMIN` | Multi-panelist slot search |
| `/api/candidate/interviews` | GET | `CANDIDATE` | Candidate's own scheduled interviews |

---

## 4. Privacy-Safe Redaction & Defense Against Leaks

### 4.1 Redacted Candidate View
`CandidateInterviewScheduleController` returns `CandidateInterviewScheduleDto` where:
- Internal interviewer notes, scorecard links, recruiter-only instructions, and interviewer private email addresses are absent.
- Only the interview round name, scheduled time (localized to candidate's requested time zone), duration, and meeting link are provided.

### 4.2 Sanitized Conflict Exceptions
When an interviewer is double-booked:
- The internal error message indicates that the interviewer is unavailable during the requested time window.
- The name, email, or application details of the *conflicting* candidate are **never included** in the error payload, eliminating cross-candidate data leaks.

