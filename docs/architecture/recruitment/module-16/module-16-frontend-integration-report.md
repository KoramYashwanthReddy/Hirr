# Module 16 — Frontend Integration Report

## 1. Candidate Application Interface

The candidate-facing application experience is implemented in Vanilla JavaScript and standard HTML/CSS:
- **Location**: `src/main/resources/static/app/user/job-detail/apply-job-modal/`
  - `apply-job-modal.js`
  - `apply-job-modal.html`
  - `apply-job-modal.css`

---

## 2. Integration Flow & User Experience

```
 [ Candidate views Job Detail ]
              │
              ▼
    Clicks "Apply Now"
              │
              ▼
   GET /api/v1/applications/jobs/{jobId}/eligibility
              │
     ┌────────┴────────┐
     │                 │
[Eligible]       [Ineligible]
     │                 │
     │                 ▼
     │        Display blocking alert banner
     │        - "Application deadline has passed"
     │        - "Reapplication cooldown: X days left"
     │        - "You have an active application"
     │        Disable submit button
     ▼
Check Requirements:
1. `requireResume = true`?
   -> Fetch user documents via `GET /api/v1/users/me/resumes`
   -> Auto-select primary resume, allow switching
2. `hasDynamicForm = true`?
   -> Fetch form schema via `GET /api/v1/jobs/{jobId}/form`
   -> Dynamically render input fields (radio, text, number, select)
              │
              ▼
Candidate fills form and clicks "Submit Application"
              │
              ▼
POST /api/v1/applications/jobs/{jobId}/apply
              │
     ┌────────┴────────┐
     │                 │
[Success: 201]    [Failure: 400/409]
     │                 │
     ▼                 ▼
Show Success Modal  Show detailed error notification
Redirect to track
```

---

## 3. Dynamic Form Field Rendering

The modal's Vanilla JS script parses the dynamic form schema returned by `getJobForm(jobId)`:
- Renders input elements based on `fieldType` (`TEXT`, `NUMBER`, `SELECT`, `RADIO`, `CHECKBOX`, `TEXTAREA`).
- Enforces HTML5 validation attributes (`required`, `min`, `max`, `pattern`).
- Serializes form responses into an object mapping `fieldKey -> value` matching the backend DTO structure expected by `JobApplicationRequest.dynamicFormAnswers`.
- Handles empty or optional fields cleanly without throwing runtime JavaScript errors.

