# Dynamic Job Form Engine — Domain Ownership Contract & Decoupling Architecture
## Architectural Segregation of Form Definition, Versioned Schema Lifecycle, and Submitted Candidate Answers

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-04  
**Module:** 02 of 50 — Domain Boundaries & Single-Writer Ownership  
**Status:** Architecture Approved  

---

## 1. Executive Summary & Repository Discovery

The HirrApp Dynamic Job Form Engine provides companies and recruiters with dynamic, customizable candidate screening questions, branch logic, and reusable application templates. 

Investigation of the codebase reveals that the Dynamic Job Form Engine is implemented under:
- **Entities & Persistence:**
  - `com.hyrrapp.modules.jobs.form.entity.JobForm` (`job_forms`)
  - `com.hyrrapp.modules.jobs.form.entity.JobFormVersion` (`job_form_versions`)
  - `com.hyrrapp.modules.jobs.form.enums.JobFormFieldType`, `JobFormVersionStatus`
- **Engine Services & Contracts:**
  - `com.hyrrapp.modules.jobs.form.service.DynamicJobFormService`
  - `com.hyrrapp.modules.jobs.form.service.impl.DynamicJobFormServiceImpl`
- **Application Integration:**
  - `com.hyrrapp.modules.application.entity.JobApplication` (lines 87-91: `formVersionId`, `formAnswersJson`)
  - `com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl` (lines 656-678)

Crucially, **the engine already employs scalar IDs (`companyId`, `jobId`, `formId`, `formVersionId`)** rather than direct `@ManyToOne` entity graph joins. However, the monolith currently couples `JobApplicationServiceImpl` to `DynamicJobFormService` via in-memory Spring `ObjectProvider`. This document codifies the strict domain boundary between the **Job Domain** (`hyrrapp-job-service`) and the **Application Domain** (`hyrrapp-application-service`).

---

## 2. Dynamic Job Form Engine Ownership Decision Matrix

| Capability | Authoritative Owner | Storage / Physical Table | Lifecycle & Invariants | Consumer Domains | Access Pattern |
|---|---|---|---|---|---|
| **Form Container / Definition** | `hyrrapp-job-service` | `job_forms` | Mutable draft container; scoped by `companyId` and `jobId`; supports reusable templates (`is_template = true`). | Frontend, Application Service | REST `/api/v1/jobs/{jobId}/form` |
| **Form Schema & Versions** | `hyrrapp-job-service` | `job_form_versions` | **IMMUTABLE** once published (`status = PUBLISHED`). Stored as serialized JSON schema (`schema_json`). | Frontend, Application Service | REST `/internal/v1/jobs/{jobId}/form-schema` |
| **Question Definitions & Types** | `hyrrapp-job-service` | Embedded in `schema_json` (`JobFormFieldDto`) | Defines `fieldKey`, `label`, `fieldType` (`TEXT`, `NUMBER`, `DROPDOWN`, `BOOLEAN`, `FILE`, etc.), `required`. | Frontend Form Renderer | Read-only schema DTO |
| **Validation Rules** | `hyrrapp-job-service` | Embedded in `schema_json` (`FieldValidationRules`) | Regex, min/max length, number bounds, allowed options. | Frontend Form Validator, Application Service | Embedded in Schema DTO |
| **Conditional Branch Logic** | `hyrrapp-job-service` | Embedded in `schema_json` (`FieldConditionalRule`) | Evaluates dependent field visibility based on trigger field values. | Frontend Renderer, Backend Validator | Embedded in Schema DTO |
| **Job-to-Form Association** | `hyrrapp-job-service` | `job_forms.job_id` | 1-to-1 association per job requisition. Managed by recruiter when editing job. | Gateway, Application Service | REST API |
| **Published Form Snapshot** | `hyrrapp-job-service` | `job_form_versions` | Freezes schema state. Creating a new version increments `version_number` and leaves past versions untouched. | Application Service | REST API (Cached with 24h TTL) |
| **Submitted Candidate Answers** | `hyrrapp-application-service` | `job_applications.form_answers_json` | **IMMUTABLE CANDIDATE SNAPSHOT**. Application owns candidate responses. Job domain CANNOT mutate answers. | Recruiter Portal, Hiring Team | REST `/api/v1/applications/{id}` |
| **Submission-Time Version Reference** | `hyrrapp-application-service` | `job_applications.form_version_id` | Foreign key reference to the exact `JobFormVersion` active at time of candidate submission. | Application Service, Recruiter View | Stored in `job_applications` table |
| **Answer Validation on Submission** | `hyrrapp-job-service` (Service API) | In-memory evaluation | Authoritative server-side validation against the specified `formVersionId`. | Application Service | Synchronous REST `/internal/v1/jobs/{jobId}/forms/validate` |
| **Form Rendering DTO** | `hyrrapp-shared-contracts` | Shared Contract Library | DTO contracts: `JobFormFieldDto`, `FieldValidationRules`, `FieldConditionalRule`. | Frontend, Gateway, Microservices | Compile-time dependency |
| **Search Indexing of Form Fields** | `hyrrapp-search-service` | Elasticsearch / OpenSearch index | Derived read model. Indexed from `ApplicationSubmittedEvent` for recruiter talent search. | Recruiter Search UI | Asynchronous Kafka Consumer |
| **Audit & Version History** | `hyrrapp-job-service` | `job_form_versions` + `governance_audit_log` | Complete change log of who published which schema version and when. | Compliance, SuperAdmin | Event Stream `jobs.lifecycle.v1` |

---

## 3. Immutability, Schema Evolution & Backward Compatibility

### 3.1 The Golden Rule of Form Evolution
> **Published Form Versions are Immutable.**
> Once a `JobFormVersion` transitions to `PUBLISHED` status and receives applications, its `schema_json` row must NEVER be updated or deleted.

When a recruiter edits questions for an active job:
1. The system creates a new draft version (`version_number = N + 1`).
2. When published, `published_version` on `job_forms` updates to `N + 1`.
3. New applicants receive schema version `N + 1`.
4. Prior candidate submissions retain `form_version_id = N` and their exact `form_answers_json`.

### 3.2 Candidate Answer Presentation Invariant
When a recruiter or hiring manager reviews an application:
1. The Application Service loads `JobApplication` with `form_version_id` and `form_answers_json`.
2. The UI renders the answers using the exact schema definition corresponding to `form_version_id`.
3. Historical answers are NEVER re-validated or re-interpreted against newer schemas. Even if a field is subsequently removed from version `N + 1`, candidate answers for that field in version `N` remain visible.

---

## 4. Current Monolithic Implementation vs Target Microservices Decoupling

### 4.1 Current Monolithic Implementation (Observed)
In `com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl.java:656-678`:
```java
// Current monolith: in-memory call across domain boundaries
com.hyrrapp.modules.jobs.form.service.DynamicJobFormService formService =
        dynamicJobFormServiceProvider != null ? dynamicJobFormServiceProvider.getIfAvailable() : null;
if (formService != null) {
    com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto publishedVersion = formService.getPublishedVersionForJob(jobId);
    if (publishedVersion != null) {
        formVersionId = publishedVersion.getId();
        com.hyrrapp.modules.jobs.form.dto.JobFormValidationResultDto valResult =
                formService.validateSubmission(jobId, publishedVersion.getId(), answers);
        if (!valResult.isValid()) {
            throw new BadRequestException("Application form validation failed: " + valResult.getErrors());
        }
        sanitizedAnswersJson = objectMapper.writeValueAsString(valResult.getSanitizedAnswers());
    }
}
```

### 4.2 Target Microservices Decoupling Pattern
In the target microservices architecture:
1. `hyrrapp-application-service` calls `hyrrapp-job-service` via OpenFeign client:
```java
@FeignClient(name = "hyrrapp-job-service", path = "/internal/v1/jobs")
public interface JobFormInternalClient {

    @GetMapping("/{jobId}/form-schema/published")
    JobFormVersionDto getPublishedFormSchema(@PathVariable("jobId") Long jobId);

    @PostMapping("/{jobId}/form-schema/validate")
    JobFormValidationResultDto validateSubmission(
            @PathVariable("jobId") Long jobId,
            @RequestBody JobFormSubmissionValidationRequest request);
}
```
2. **Resilience Strategy:**
   - **Timeout:** 800ms read timeout.
   - **Circuit Breaker:** Resilience4j with 50% failure rate threshold.
   - **Fallback:** If `hyrrapp-job-service` is unreachable, `hyrrapp-application-service` checks its local Redis cache (`job:form:schema:{jobId}:published`). If absent, rejects application with HTTP 503 "Job Application Service temporarily unable to retrieve application questions. Please retry in a few moments."

---

## 5. Acceptance Criteria & Test Scenarios

To ensure safe decoupling in future modules (Module 03 contracts and Module 06/07 extraction), the following test scenarios must be satisfied:

1. **Schema Immutability Test:**
   - Create and publish Form Version 1. Submit application.
   - Update form and publish Version 2 (add new required field `years_experience`).
   - Verify that Version 1 application is still retrievable and unchanged.
   - Verify that submitting with Version 1 schema is rejected for new applicants.
2. **Cross-Service Validation Test:**
   - Application Service passes answers matching Version 2 schema to validation endpoint.
   - Verify response is `valid = true` and `sanitizedAnswers` strips unrecognized script tags or XSS payloads.
3. **Database Schema Separation Test:**
   - Verify that `job_forms` and `job_form_versions` exist exclusively in `hyrrapp_job` database schema.
   - Verify that `job_applications` exists exclusively in `hyrrapp_application` database schema.
   - Zero physical foreign keys connecting `job_applications` to `job_form_versions`.
