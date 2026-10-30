# Module 16 — Dynamic Application Form Integration

## 1. Overview

Certain job postings require custom screening questionnaires, job-specific regulatory certifications, or technical self-assessments. HirrApp provides a dedicated Dynamic Job Form subsystem located in `com.hyrrapp.modules.jobs.form`.

Module 16 establishes the complete integration loop between:
1. Canonical Job Posting configuration (`dynamicFormId`, `formVersion`).
2. `DynamicJobFormService` (`getPublishedVersionForJob`, `validateSubmission`).
3. `JobEligibilityEngine` pre-submission discovery.
4. `JobApplicationServiceImpl.applyForJob` server-side enforcement.
5. Candidate application modal (`apply-job-modal.js`) dynamic UI rendering.

---

## 2. Dynamic Form Architecture

```
                  ┌───────────────────────────────┐
                  │    Canonical Job Posting      │
                  │ (dynamicFormId, formVersion)  │
                  └──────────────┬────────────────┘
                                 │
                 queries active form version
                                 ▼
                  ┌───────────────────────────────┐
                  │    DynamicJobFormService      │
                  │ - getPublishedVersionForJob   │
                  │ - validateSubmission          │
                  └───────┬───────────────┬───────┘
                          │               │
      informs requirements│               │validates payload
                          ▼               ▼
           ┌──────────────────────┐  ┌──────────────────────┐
           │ JobEligibilityEngine │  │  JobApplication      │
           │ (Pre-flight checks)  │  │  Submission Engine   │
           └──────────────────────┘  └──────────────────────┘
```

---

## 3. Pre-flight Discovery & Requirement Population

When candidate eligibility is evaluated:
1. `JobEligibilityEngineImpl` checks if `job.getDynamicFormId() != null` or queries `dynamicJobFormService.getPublishedVersionForJob(job.getId())`.
2. If an active published form exists:
   - Sets `hasDynamicForm = true`.
   - Sets `formVersionId = publishedVersion.getId()`.
   - Adds `"Complete job-specific screening questions"` to the candidate's `requirements` list.
3. If the job references a `dynamicFormId` but the published form version cannot be resolved or is inactive:
   - Evaluates `eligible = false`.
   - Populates `reasonCodes.add("DYNAMIC_FORM_UNAVAILABLE")`.
   - Prevents candidate application until the employer publishes a valid form version.

---

## 4. Submission-Time Validation & Anti-Tampering

During application ingestion in `JobApplicationServiceImpl.applyForJob`:
1. If the job requires a dynamic form:
   - Verifies that `request.getFormVersionId()` matches the active published form version ID.
   - Forwards the candidate's answers (`request.getDynamicFormAnswers()`) to `dynamicJobFormService.validateSubmission(job.getId(), formVersionId, answers)`.
2. If answers fail schema validation (e.g., missing mandatory question, value outside acceptable range, type mismatch), the submission fails immediately with HTTP 400 Bad Request.
3. The validated answers and the associated `formVersionId` are stored directly on the `JobApplication` entity (`dynamicFormAnswersJson`, `formVersionId`), preserving an immutable snapshot of what the candidate submitted at application time.

