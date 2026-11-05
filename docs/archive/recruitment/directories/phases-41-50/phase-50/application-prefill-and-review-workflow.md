# Application Prefill & Review Workflow

## 1. Workflow Architecture
The application prefill workflow bridges the candidate's Career Passport with the employer's job requisition and dynamic application form.

```mermaid
sequenceDiagram
    autonumber
    actor Candidate
    participant Frontend as Apply Job Modal
    participant API as CareerPassportController
    participant Service as CareerPassportService
    participant FormEngine as DynamicJobFormService
    participant DB as PostgreSQL

    Candidate->>Frontend: Clicks "Apply Now" on Job
    Frontend->>API: GET /api/v1/candidates/kit/prefill?jobId=201
    API->>Service: generateApplicationPrefillKit(principal, 201)
    Service->>DB: Fetch JobPosting & candidate profile
    Service->>DB: Fetch candidate resumes & cover letters
    Service->>DB: Fetch candidate reusable answers
    Service->>FormEngine: getPublishedVersionForJob(201)
    Service->>Service: Match profile + answers to form schema
    Service->>Service: Detect missing required fields & construct consent text
    Service-->>Frontend: Return ApplicationPrefillKitDto
    Frontend-->>Candidate: Render prefilled form, resume picker, cover letter editor
    Candidate->>Frontend: Review, customize pitch, fill missing fields
    Candidate->>Frontend: Accept explicit consent & Submit
    Frontend->>API: POST /api/v1/jobs/201/applications
```

---

## 2. Prefill Mapping Engine
The prefill engine maps data in two stages:
1. **Core Candidate Profile Snapshot**:
   - `fullName`, `email`, `phone`, `city`, `headline`, `currentJobTitle`, `years_of_experience`, `linkedin`, `github`, `portfolio`.
2. **Canonical Reusable Answers**:
   - Matches keys against active dynamic form questions (`JobFormFieldDto.fieldKey`).
   - Overlays stored candidate values into the form payload.

---

## 3. Pre-Submission Review & Validation
Before allowing final submission:
- The backend evaluates all required questions in the active published form version (`JobFormVersionDto`).
- Any required field lacking a value in either profile or saved answers is returned in `missingRequiredFields`.
- If the candidate has no uploaded resumes, `"Primary Resume"` is flagged as missing.
- The UI highlights missing fields in yellow/red, guiding the candidate to supply the missing inputs before enabling the "Submit Application" button.

---

## 4. Explicit Consent Disclosure
To guarantee candidate sovereignty and GDPR/CCPA privacy compliance, the prefill kit provides an immutable consent disclosure:
> *"By submitting this application, you authorize Acme Corp to view your selected resume, cover letter, and application answers for the Lead Backend Platform Engineer requisition. A historical immutable snapshot will be created; your Career Passport and profile modifications made after submission will never alter this application record."*
The candidate must explicitly accept this disclosure before dispatching the application payload.

