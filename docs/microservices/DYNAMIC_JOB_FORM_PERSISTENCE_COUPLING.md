# Dynamic Job Form Persistence Coupling Audit

## Domain Ownership, Versioned Snapshots & Historical Submission Preservation

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 15 of 50 — Cross-Domain JPA Coupling Inventory  
**Status:** Baseline Final  

---

## 1. Subsystem Architecture & Domain Boundaries

The Dynamic Job Form Engine spans the boundary between job requisitions and candidate application submissions.
In accordance with `DYNAMIC_JOB_FORM_ENGINE_OWNERSHIP.md`:
1. **Job Domain (`hyrrapp-job-service`)**: Sole authoritative owner of `JobForm` (`job_forms`) and `JobFormVersion` (`job_form_versions`).
2. **Application Domain (`hyrrapp-application-service`)**: Sole authoritative owner of `JobApplication` (`job_applications`), `JobApplicationSubmissionLedger`, and historical form answers.

## 2. Persistence Entity Audit

### Entity 1: `JobForm` (`com.hyrrapp.modules.jobs.form.entity.JobForm`)
- **Table:** `job_forms`
- **Identifiers:** `id` (BIGSERIAL), `companyId` (scalar `Long`), `jobId` (scalar `Long`).
- **Coupling Status:** **CLEAN**. Already uses scalar identifiers. Zero physical JPA joins to `Company` or `JobPosting`.

### Entity 2: `JobFormVersion` (`com.hyrrapp.modules.jobs.form.entity.JobFormVersion`)
- **Table:** `job_form_versions`
- **Identifiers:** `id` (BIGSERIAL), `formId` (scalar `Long`), `versionNumber` (Integer).
- **Payload:** `schemaJson` (TEXT, 30,000 chars) storing immutable JSON array of form fields.
- **Coupling Status:** **CLEAN**. Pure versioned snapshot design.

### Entity 3: `JobApplication` (`com.hyrrapp.modules.application.entity.JobApplication`)
- **Table:** `job_applications`
- **Form Reference:** `form_version_id` (scalar `Long formVersionId`).
- **Submission Answers:** `form_answers_json` (TEXT) storing sanitized immutable JSON map of candidate responses.
- **Coupling Status:** **CLEAN**. Zero JPA `@ManyToOne` join to `JobFormVersion`.

## 3. Runtime Verification of Cross-Domain Service Coupling

Inspection of `JobApplicationServiceImpl.java` (lines 656-678) confirmed:
```java
// 3. Dynamic Form Answer Validation
Long formVersionId = request != null ? request.getFormVersionId() : null;
String sanitizedAnswersJson = null;
com.hyrrapp.modules.jobs.form.service.DynamicJobFormService formService =
        dynamicJobFormServiceProvider != null ? dynamicJobFormServiceProvider.getIfAvailable() : null;
if (formService != null) {
    com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto publishedVersion = formService.getPublishedVersionForJob(jobId);
    if (publishedVersion != null) {
        formVersionId = publishedVersion.getId();
        Map<String, Object> answers = (request != null && request.getFormAnswers() != null)
                ? request.getFormAnswers() : Collections.emptyMap();
        JobFormValidationResultDto valResult =
                formService.validateSubmission(jobId, publishedVersion.getId(), answers);
        if (!valResult.isValid()) {
            throw new BadRequestException("Application form validation failed: " + valResult.getErrors());
        }
        sanitizedAnswersJson = objectMapper.writeValueAsString(valResult.getSanitizedAnswers());
    }
}
```

### Architectural Findings:
1. **Decoupled Spring Bean Injection:** Uses `ObjectProvider<DynamicJobFormService>`, making the in-memory bean optional.
2. **Immutable Snapshot Storage:** Application submission stores `formVersionId` and `sanitizedAnswersJson`, ensuring historical submissions remain verifiable even if subsequent form versions are published or archived.
3. **Extraction Readiness:** Ready for microservices extraction in Module 23/25. In target state, `validateSubmission` becomes a REST call to `hyrrapp-job-service:8084/internal/v1/jobs/{jobId}/form/validate`.
