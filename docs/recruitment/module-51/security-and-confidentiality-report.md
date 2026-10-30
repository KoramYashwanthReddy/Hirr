# Module 51 — Security, Authorization & Confidentiality Report

## 1. Confidentiality Invariant (Zero Recruiter Leakage)

Candidate planning notes, personal prioritization levels, and follow-up deadlines are highly sensitive. If an employer or recruiter could see that a candidate marked their offer as `LOW` priority or added a note like *"Only accept if Google or Meta rejections come through"*, it would severely undermine the candidate's bargaining power and trust in HirrApp.

### Architectural Defenses:
1. **Isolated Data Schema**: Priorities and tasks are stored in separate tables (`candidate_application_priorities`, `candidate_planner_tasks`) that are never joined into recruiter queries, applicant pipeline tables, or ATS candidate review payloads.
2. **Controller Boundary**: Endpoints reside strictly under `/api/v1/candidates/planner/**`. Recruiter and tenant endpoints (`/api/v1/recruiters/**`, `/api/v1/tenant/**`) have no access to these tables.
3. **Strict Principal Scoping**: Every query filters by `candidate_user_id = :userId`.

---

## 2. Resource Ownership Validation

When a candidate creates or updates a priority or task linked to a `job_application_id` or `interview_id`, the system explicitly asserts:
```java
JobApplication app = jobApplicationRepository.findById(applicationId)
    .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

if (!app.getCandidate().getId().equals(currentUser.getId())) {
    throw new AccessDeniedException("You are not authorized to manage planning tasks for this application");
}
```
If an adversary attempts to attach a task or priority to another user's application, the system throws Spring Security's `AccessDeniedException`, which converts to `HTTP 403 Forbidden`.

Automated tests in `CandidateApplicationPlannerTest` verify this defense explicitly:
- `shouldRejectCreatingTaskForForeignApplication` -> throws `AccessDeniedException`
- `shouldRejectCreatingTaskForForeignInterview` -> throws `AccessDeniedException`
- `shouldRejectSettingPriorityOnForeignApplication` -> throws `AccessDeniedException`

---

## 3. Rate Limiting & Denial of Service Protection

- Free-tier accounts are restricted to 50 active tasks.
- Personal notes are constrained to 4,000 characters.
- Reminder dispatch utilizes unique `idempotency_key` (`planner-rem-{taskId}-{remindAt}`) to prevent duplicate notifications during network retry or scheduler concurrency.
- In background scheduler, tasks transitioning to `PROCESSING` use transactional isolation with a 5-minute timeout recovery to avoid stuck reminders.

