# DYNAMIC JOB FORM CROSS-SERVICE CONTRACT SPECIFICATION

## HirrApp Microservices Migration — Module 06

**Document Code:** CONTRACT-SPEC-DYNAMIC-FORM-ENGINE  
**Domains Involved:** Job Requisition Domain (`hyrrapp-job-service`) & Application Domain (`hyrrapp-application-service`)  
**Shared Contract Package:** `com.hyrrapp.common.contract.form`  
**Status:** CANONICAL & ENFORCED  

---

## 1. Cross-Domain Sequence Architecture

The Dynamic Job Form Engine spans the boundary between Job creation and Candidate application submission:

```
[ Recruiter ]
      |
      | 1. Configures questions & Publishes Form (Version N)
      v
[ hyrrapp-job-service ] ------------------------> [ job_form_versions (Status=PUBLISHED, Immutable) ]
      |
      | 2. GET /internal/v1/jobs/{jobId}/form-schema
      v
[ hyrrapp-application-service ]
      ^
      | 3. Candidate POST /api/jobs/{id}/apply (Answers against Version N)
[ Candidate ]
      |
      | 4. POST /internal/v1/jobs/{jobId}/form-schema/validate
      v
[ hyrrapp-job-service ] (Validates constraints, regex, and conditional rules)
      |
      | 5. Return JobFormValidationResultDto (valid=true, sanitizedAnswers)
      v
[ hyrrapp-application-service ] -----------------> [ job_applications (form_version_id=N, form_answers_json) ]
```

---

## 2. Invariant Rules & Single-Writer Ownership

### Invariant 1: Published Schemas are Strictly Immutable
* Once a `JobFormVersionDto` has status `PUBLISHED`, its fields and validation rules are permanently frozen.
* Any changes or question updates by recruiters in `hyrrapp-job-service` result in a new draft version ($N + 1$).
* Deleting or updating a published row in `job_form_versions` is strictly prohibited.

### Invariant 2: Candidate Submissions are Preserved as Immutable Snapshots
* When a candidate applies, `hyrrapp-application-service` stores the exact answers in `FormAnswerSnapshotDto` paired with the immutable `formVersionId`.
* Historical applications are never re-evaluated or altered when recruiters publish subsequent form versions ($N + 1$).

### Invariant 3: Zero Shared Persistence
* `hyrrapp-job-service` never reads from or writes to `job_applications`.
* `hyrrapp-application-service` never reads from or writes to `job_forms` or `job_form_versions`.
* Communication is mediated exclusively via the shared contract DTOs in `com.hyrrapp.common.contract.form`.

---

## 3. Dynamic Field & Validation Specifications

### 3.1 Field Types (`JobFormFieldType`)
Supported types: `TEXT`, `TEXTAREA`, `NUMBER`, `DROPDOWN`, `MULTI_SELECT`, `BOOLEAN`, `DATE`, `FILE_UPLOAD`.

### 3.2 Validation Rules (`FieldValidationRules`)
* `minLength`, `maxLength`: String length bounds.
* `minValue`, `maxValue`: Numeric range bounds.
* `regex`: Regular expression pattern matching.
* `customErrorMessage`: Recruiter-customized validation error message.

### 3.3 Conditional Branching (`FieldConditionalRule`)
* `triggerFieldKey`: Field key whose value triggers conditional visibility.
* `triggerValue`: Value that satisfies the condition.
* `operator`: Comparison operator (`EQUALS`, `NOT_EQUALS`, `CONTAINS`, `GREATER_THAN`, `LESS_THAN`).
* `action`: UI action (`SHOW` or `HIDE`).
* When a dependent field is hidden due to condition evaluation, its `required` constraint is automatically bypassed during backend validation.
