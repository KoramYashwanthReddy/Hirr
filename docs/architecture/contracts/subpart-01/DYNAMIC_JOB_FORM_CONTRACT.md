# Dynamic Job Form Engine Contract Specification
## Definitive Architectural Contract Between Job Requisition Schema and Candidate Application Submissions

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-FORM-ENGINE  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Domain Boundary & Core Invariants

The Dynamic Job Form Engine operates across the strict boundary separating the **Job Domain** (`hyrrapp-job-service`) and the **Application Domain** (`hyrrapp-application-service`):

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter
    actor Candidate
    participant JobService as hyrrapp-job-service
    participant AppService as hyrrapp-application-service
    participant DB_Job as Job DB (job_forms)
    participant DB_App as App DB (job_applications)

    Recruiter->>JobService: Configure questions & Publish Form (Version N)
    JobService->>DB_Job: Freeze JobFormVersion (Status = PUBLISHED, Immutable)
    
    Candidate->>JobService: GET /api/jobs/{id}/application-form
    JobService-->>Candidate: Return Published Form Schema Version N
    
    Candidate->>AppService: POST /api/jobs/{id}/apply (Answers + formVersionId = N)
    AppService->>JobService: POST /internal/v1/jobs/{id}/form-schema/validate
    JobService-->>AppService: Return Validation Result (valid = true, sanitizedAnswers)
    AppService->>DB_App: INSERT job_applications (form_version_id=N, form_answers_json)
    AppService-->>Candidate: Application Confirmed (Status = APPLIED)
```

### Invariant 1: Published Schemas are Strictly Immutable
Once a `JobFormVersion` transitions to `PUBLISHED` status, its row in `job_form_versions` must NEVER be updated or deleted. Any modification by recruiters creates a new draft version ($N + 1$).

### Invariant 2: Candidate Answers are Authoritative Snapshots
The Application Domain stores the candidate's exact responses in `job_applications.form_answers_json`, paired with `form_version_id`. When recruiters review applications, the answers are rendered against schema version $N$, even if version $N + 1$ has since been published.

---

## 2. Dynamic Field Schema Specification (`JobFormFieldDto`)

Every question in a job application form adheres to the schema:

```json
{
  "fieldKey": "years_experience",
  "label": "How many years of relevant software engineering experience do you have?",
  "fieldType": "NUMBER",
  "required": true,
  "helpText": "Include all professional full-time experience",
  "placeholder": "e.g. 5",
  "displayOrder": 1,
  "options": [],
  "validationRules": {
    "minValue": 0,
    "maxValue": 50,
    "customErrorMessage": "Years of experience must be between 0 and 50"
  },
  "conditionalRule": null
}
```

### Supported Field Types (`JobFormFieldType`)
1. `TEXT`: Single-line text input.
2. `TEXTAREA`: Multi-line text input.
3. `NUMBER`: Numeric integer or decimal input.
4. `DROPDOWN`: Single-select dropdown from `options` array.
5. `MULTI_SELECT`: Multi-select checkboxes from `options` array.
6. `BOOLEAN`: Yes/No toggle or checkbox.
7. `DATE`: ISO-8601 calendar date picker.
8. `FILE_UPLOAD`: Document attachment (links to `resumeDocumentId`).

---

## 3. Validation and Conditional Logic Contracts

### 3.1 Field Validation Rules (`FieldValidationRules`)
```json
{
  "minLength": 2,
  "maxLength": 500,
  "minValue": 0,
  "maxValue": 1000000,
  "regex": "^[A-Za-z0-9 ]+$",
  "customErrorMessage": "Only alphanumeric characters are permitted"
}
```

### 3.2 Conditional Visibility Rules (`FieldConditionalRule`)
Conditional rules allow dynamic branching (showing or hiding dependent questions):
```json
{
  "triggerFieldKey": "work_authorization",
  "triggerValue": "NEEDS_SPONSORSHIP",
  "action": "SHOW"
}
```
* **Evaluation Contract:** If `work_authorization` equals `"NEEDS_SPONSORSHIP"`, the dependent field (e.g. `"visa_type"`) becomes visible and its `required` constraint is enforced. If the trigger condition is false, the dependent field is hidden and skipped during backend validation.

---

## 4. Internal Validation REST Contract (`/internal/v1/jobs/{jobId}/form-schema/validate`)

### Request Payload (`JobFormSubmissionValidationRequest`)
```json
{
  "jobId": 102,
  "formVersionId": 3,
  "answers": {
    "years_experience": 6,
    "work_authorization": "NEEDS_SPONSORSHIP",
    "visa_type": "H1-B"
  }
}
```

### Response Payload (`JobFormValidationResultDto`)
```json
{
  "valid": true,
  "errors": {},
  "sanitizedAnswers": {
    "years_experience": 6,
    "work_authorization": "NEEDS_SPONSORSHIP",
    "visa_type": "H1-B"
  }
}
```
If validation fails:
```json
{
  "valid": false,
  "errors": {
    "years_experience": "Years of experience must be between 0 and 50"
  },
  "sanitizedAnswers": null
}
```
* **Sanitization Invariant:** The validation engine strips unrecognized HTML, JavaScript tags, and unapproved keys from candidate submissions before returning `sanitizedAnswers`.
