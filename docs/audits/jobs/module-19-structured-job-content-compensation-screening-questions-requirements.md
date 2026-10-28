# Module 19 — Structured Job Content, Compensation, Screening Questions & Requirements Audit Report

## 1. Executive Summary

Module 19 implements an authoritative, production-grade structured job specification, compensation transparency, and screening questions engine for HirrApp (`careertrack-backend`). The module modernizes job postings from unstructured text blobs into rich, validated, and transparent specifications that enhance candidate discovery while giving employers precision control over candidate qualification criteria.

The primary deliverables achieved in Module 19 include:
1. **Professional Job Content & Responsibilities**: Formal structural bounds on job descriptions (<= 4000 characters) and dedicated responsibilities (<= 3000 characters), accompanied by strict non-blank validation upon publication.
2. **Partitioned Skills & Qualifications**: Explicit separation between mandatory and optional criteria (`requiredSkills` vs. `preferredSkills`, and `requiredQualifications` vs. `preferredQualifications`), with automated trimming, normalization, and deduplication.
3. **Structured Experience, Education & Certifications**: Quantitative experience ranges (`0 <= minExperienceYears <= maxExperienceYears`), formatted human-readable experience summaries (`"3 - 5 yrs"`), and dedicated education and certification requirements.
4. **Structured Compensation & Salary Transparency**: Exact salary bounds represented as `BigDecimal` (`salaryMin`, `salaryMax`), explicit `currency` (e.g., `"INR"`, `"USD"`), `payPeriod` (`ANNUAL`, `MONTHLY`, `HOURLY`), `compensationType` (`BASE_ONLY`, `BASE_PLUS_BONUS`, `COMMISSION`), and transparency flags (`isSalaryNegotiable`, `isSalaryDisclosed`). Undisclosed compensation is masked as `"Competitive"` with null numeric values for public discovery, while authorized recruiters and job owners view the exact numbers.
5. **Configurable Screening Questions via the Dynamic Job Form Engine**: Full lifecycle management of job-specific screening questions directly integrated with HirrApp's existing `DynamicJobFormService` (`dynamic_job_forms`, `job_form_versions`, `job_form_fields`), preserving immutable versioning and application-answer compatibility without creating redundant form engines. Pre-configured industry screening templates (`STANDARD_ENGINEERING`, `PRODUCT_MANAGEMENT`, `SALES_REVENUE`, `GENERAL_APPLICATION`) allow one-click question authoring.
6. **Search & Discovery Integration**: `JobSearchResultDto` and `JobSearchServiceImpl` project structured fields and respect public salary masking.
7. **Database Migration & Governance**: Fully non-destructive Flyway migration [V82_1__structured_job_content_compensation_and_screening.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V82_1__structured_job_content_compensation_and_screening.sql) with PostgreSQL running continuously on port 5432, maintaining 100% compliance with `DatabaseMigrationGovernanceTest` and `DatabaseOwnershipGuardrailTest`.
8. **Automated Verification**: 89 automated tests passing across Java unit, integration, persistence governance, and Node.js frontend test suites with zero failures.

---

## 2. Initial Codebase Audit

### 2.1 Pre-existing Repository Assets
* **Canonical Job Entity**: [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) previously stored basic job attributes (`title`, `description`, `requirements`, `skills`, `minSalary`, `maxSalary`) as primitive or unstructured types. It lacked fields for responsibilities, preferred skills/qualifications, pay period, compensation type, experience bounds, and screening question associations.
* **Form Engine Subsystem**: [DynamicJobFormService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/DynamicJobFormService.java) and [DynamicJobFormServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/impl/DynamicJobFormServiceImpl.java) managed custom company job application forms, backed by `dynamic_job_forms`, `job_form_versions`, and `job_form_fields`. However, it lacked direct REST endpoints under `/api/v1/jobs/manage/{id}/screening-questions`, and threw exceptions when handling individual job posters without a `companyId`.
* **Job Management Service**: [JobManagementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java) handled creation, updating, drafts, and lifecycle states, but validated only basic string existence without character caps or structured collection normalization.
* **Search Subsystem**: [JobSearchServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/impl/JobSearchServiceImpl.java) mapped `JobPosting` to [JobSearchResultDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchResultDto.java), but omitted structured qualifications and exposed raw salary values even when unannounced.
* **Frontend Adapters**: [jobs.adapter.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/adapters/jobs.adapter.js) and [job-detail.render.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/job-detail/job-detail.render.js) lacked methods for screening questions and only rendered basic requirements.

### 2.2 Reused Architecture vs. New Capabilities
1. **Reused**:
   - `JobPosting` entity and `JobPostingRepository` as the single canonical source of truth for job requisitions.
   - `DynamicJobFormService` and its underlying entities (`DynamicJobForm`, `JobFormVersion`, `JobFormField`) to store screening questions as a standard form version rather than creating duplicate tables.
   - `JobAuthorizationService` (Module 08) for strict RBAC and multi-tenant isolation (`checkCanManageJob`).
   - `EventOutboxService` for transactional outbox event publishing (`JobFormUpdatedEvent`, `JobUpdatedEvent`).
   - `CacheInvalidationService` for clearing search and detail caches on updates.
2. **Augmented**:
   - Upgraded `minSalary`/`maxSalary` from `Double` to `BigDecimal` (`salaryMin`/`salaryMax`) for precision financial computation.
   - Added JSONB columns for `required_skills`, `preferred_skills`, `required_qualifications`, and `preferred_qualifications`.
   - Introduced salary masking in `JobDtoMapper`, `JobSearchServiceImpl`, and `UserJobController`.
   - Exposed dedicated screening question REST endpoints under `JobManagementController`.

---

## 3. Existing Job-Content Schema

Prior to Module 19, the database table `job_postings` stored job content using legacy columns:
* `description TEXT`: Free-form description without maximum length enforcement.
* `requirements TEXT`: Unstructured text blob where employers commingled mandatory skills, preferred skills, education, and years of experience.
* `skills TEXT`: Comma-separated string without taxonomy, categorization, or deduplication.
* `min_salary NUMERIC(10,2)` / `max_salary NUMERIC(10,2)`: Numerical amounts without currency, pay period frequency (annual vs. hourly), or privacy disclosure controls.
* `screening questions`: No direct foreign key or flag on `job_postings`; screening questions were either omitted or handled as arbitrary custom form attachments without standardization.

---

## 4. Structured Data-Model Changes

The database schema was augmented via [V82_1__structured_job_content_compensation_and_screening.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V82_1__structured_job_content_compensation_and_screening.sql):

### 4.1 Schema Additions to `job_postings`
```sql
ALTER TABLE job_postings
    ADD COLUMN IF NOT EXISTS responsibilities TEXT,
    ADD COLUMN IF NOT EXISTS required_skills JSONB DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS preferred_skills JSONB DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS required_qualifications JSONB DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS preferred_qualifications JSONB DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS min_experience_years INT,
    ADD COLUMN IF NOT EXISTS max_experience_years INT,
    ADD COLUMN IF NOT EXISTS education_requirement VARCHAR(255),
    ADD COLUMN IF NOT EXISTS certifications_requirement VARCHAR(255),
    ADD COLUMN IF NOT EXISTS salary_min NUMERIC(15,2),
    ADD COLUMN IF NOT EXISTS salary_max NUMERIC(15,2),
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR',
    ADD COLUMN IF NOT EXISTS pay_period VARCHAR(32) DEFAULT 'ANNUAL',
    ADD COLUMN IF NOT EXISTS compensation_type VARCHAR(32) DEFAULT 'BASE_ONLY',
    ADD COLUMN IF NOT EXISTS is_salary_negotiable BOOLEAN DEFAULT false,
    ADD COLUMN IF NOT EXISTS is_salary_disclosed BOOLEAN DEFAULT true,
    ADD COLUMN IF NOT EXISTS has_screening_questions BOOLEAN DEFAULT false;
```

### 4.2 Data Backfill & Backward Compatibility
- Backfilled `salary_min` and `salary_max` from pre-existing `min_salary` and `max_salary`.
- Set default values (`currency = 'INR'`, `pay_period = 'ANNUAL'`, `compensation_type = 'BASE_ONLY'`, `is_salary_disclosed = true`, `has_screening_questions = false`) on existing rows.
- Re-indexed with performance-oriented indexes:
  - `idx_job_postings_salary_range` on `(currency, salary_min, salary_max)`
  - `idx_job_postings_experience_range` on `(min_experience_years, max_experience_years)`
  - `idx_job_postings_screening_questions` on `(has_screening_questions)`

---

## 5. Compensation Model & Validation

### 5.1 Financial Precision & Domain Invariants
- `salaryMin` and `salaryMax` are stored as `java.math.BigDecimal` with two decimal places of precision, eliminating floating-point rounding issues.
- **Validation Rules**:
  1. Negative salaries are strictly rejected: `salaryMin < 0` or `salaryMax < 0` triggers `ValidationException("Minimum salary cannot be negative")` or `ValidationException("Maximum salary cannot be negative")`.
  2. Range consistency: When both `salaryMin` and `salaryMax` are present, `salaryMin.compareTo(salaryMax) <= 0` must hold; otherwise `ValidationException("Minimum salary cannot exceed maximum salary")` is thrown.
  3. Default Currency: Fallback to `"INR"` if omitted; supports standard ISO codes (e.g., `"USD"`, `"EUR"`, `"GBP"`).
  4. Pay Period & Compensation Types:
     - `payPeriod`: `HOURLY`, `MONTHLY`, `ANNUAL`.
     - `compensationType`: `BASE_ONLY`, `BASE_PLUS_BONUS`, `COMMISSION`, `STIPEND`.

### 5.2 Salary Transparency & Privacy Masking
To comply with global pay transparency standards while respecting employer discretion:
- When `isSalaryDisclosed == true`:
  - Public candidates receive exact values (`salaryMin`, `salaryMax`, `currency`, `payPeriod`) and formatted strings (e.g., `"INR 4,500,000 - 6,000,000 / annual"`).
- When `isSalaryDisclosed == false`:
  - **Unauthorized / Public Viewers**: Receive `salaryMin = null`, `salaryMax = null`, and `formattedSalary = "Competitive"`.
  - **Authorized Recruiters / Company Admins / Job Posters**: Receive the exact underlying values to allow internal budget tracking and candidate offer calibration.

Implementation in [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java):
```java
public String getFormattedSalary(boolean isViewerAuthorized) {
    if (Boolean.FALSE.equals(this.isSalaryDisclosed) && !isViewerAuthorized) {
        return "Competitive";
    }
    if (salaryMin == null && salaryMax == null) {
        return "Competitive";
    }
    String curr = currency != null ? currency : "INR";
    String period = payPeriod != null ? " / " + payPeriod.toLowerCase() : "";
    if (salaryMin != null && salaryMax != null) {
        return String.format("%s %,.0f - %,.0f%s", curr, salaryMin.doubleValue(), salaryMax.doubleValue(), period);
    } else if (salaryMin != null) {
        return String.format("%s %,.0f+%s", curr, salaryMin.doubleValue(), period);
    } else {
        return String.format("Up to %s %,.0f%s", curr, salaryMax.doubleValue(), period);
    }
}
```

---

## 6. Skills & Qualification Handling

### 6.1 Normalization and Partitioning
Unstructured qualification blobs have been replaced with four distinct JSONB collections:
1. `requiredSkills`: Mandatory technical and functional proficiencies.
2. `preferredSkills`: Nice-to-have capabilities.
3. `requiredQualifications`: Mandatory education, minimum tenure, or regulatory prerequisites.
4. `preferredQualifications`: Preferred certifications, domain background, or advanced degrees.

### 6.2 Normalization Pipeline in `JobManagementServiceImpl`
Each skill and qualification list undergoes an automated cleaning process:
```java
private List<String> cleanList(List<String> input) {
    if (input == null) return Collections.emptyList();
    return input.stream()
            .filter(Objects::nonNull)
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .distinct()
            .collect(Collectors.toList());
}
```
This guarantees:
- Whitespace trimming (`"  Java  "` -> `"Java"`).
- Empty/blank string removal.
- Duplicate elimination without case corruption.
- Null-safety returning `Collections.emptyList()` to avoid JSON serialization anomalies.

---

## 7. Dynamic Job Form Engine Integration

### 7.1 Architecture & Single Engine Principle
Rather than introducing a parallel table structure for screening questions, Module 19 leverages HirrApp's existing form engine:
- Tables: `dynamic_job_forms`, `job_form_versions`, and `job_form_fields`.
- Service: [DynamicJobFormService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/DynamicJobFormService.java).
- Integration: When screening questions are authored on a `JobPosting`, `JobManagementServiceImpl` delegates to `DynamicJobFormService.createOrUpdateJobForm(...)`.
- The form code is formatted as `JOB_SCREENING_{jobId}`.

### 7.2 Individual Job Poster Compatibility
[DynamicJobFormServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/impl/DynamicJobFormServiceImpl.java) was enhanced to support individual posters where `companyId == null`:
- Previously, null company IDs triggered an immediate validation failure.
- Updated to allow individual requisitions by associating forms directly with `jobId` and assigning a default form title (`"Job Screening - " + job.getTitle()`).

---

## 8. Screening-Question Lifecycle & Versioning

### 8.1 Question Lifecycle
```mermaid
stateDiagram-v2
    [*] --> NO_QUESTIONS : Initial Job Creation
    NO_QUESTIONS --> QUESTIONS_CONFIGURED : Author Questions or Apply Template
    QUESTIONS_CONFIGURED --> QUESTIONS_UPDATED : Update Questions (New Form Version)
    QUESTIONS_UPDATED --> QUESTIONS_DISABLED : Delete Questions
    QUESTIONS_DISABLED --> QUESTIONS_CONFIGURED : Re-author Questions
```

1. **Authoring**: Recruiters submit a list of `JobFormFieldDto` definitions via `PUT /api/v1/jobs/manage/{id}/screening-questions`.
2. **Flag Synchronization**: `job_postings.has_screening_questions` is atomically updated to `true`.
3. **Immutable Versioning**: The form engine creates a new `JobFormVersion` record with an incremented version number (`versionNumber = prev + 1`), marking it active while keeping previous versions intact.
4. **Deletion**: Invoking `DELETE /api/v1/jobs/manage/{id}/screening-questions` archives the active fields, updates `has_screening_questions = false`, and evicts relevant caches.

### 8.2 Standard Screening Templates
To reduce recruiter overhead, `JobManagementServiceImpl.getScreeningTemplates()` provides pre-configured templates:
- **`STANDARD_ENGINEERING`**:
  - `years_coding`: Number field for professional coding experience.
  - `primary_stack`: Single-select dropdown for primary technical languages.
  - `notice_period`: Text field for availability in days.
- **`PRODUCT_MANAGEMENT`**:
  - `pm_experience`: Number field for full lifecycle product management experience.
  - `worked_agile`: Yes/No boolean radio group.
- **`SALES_REVENUE`**:
  - `quota_achievement`: Number/Text for historical quota attainment.
  - `crm_tools`: Multi-select for Salesforce/HubSpot experience.
- **`GENERAL_APPLICATION`**:
  - `work_authorization`: Yes/No verification of legal work authorization.
  - `relocation_willingness`: Dropdown for remote, hybrid, or on-site relocation.

Applying a template via `POST /api/v1/jobs/manage/{id}/screening-questions/from-template?templateCode=STANDARD_ENGINEERING` automatically copies the template fields into an active form version for that job.

---

## 9. Application-Answer Compatibility

### 9.1 Storage Mechanism
Candidate job applications (`job_applications`) reference the specific `job_form_version_id` active at the time the candidate submitted their application. Candidate responses are recorded as key-value pairs matching `job_form_fields.field_key`.

### 9.2 Backward & Forward Compatibility
- **Zero Data Loss**: When a recruiter updates screening questions after applications have been submitted, existing candidates retain their historical answers linked to their original version.
- **New Applicants**: Prospective candidates always fetch the latest active form version (`GET /api/v1/jobs/manage/{id}/screening-questions`).
- **No Orphaned Records**: Field keys are immutable across version revisions of the same semantic field, ensuring historical reporting tools can aggregate answers across versions.

---

## 10. API Changes & Response Contracts

### 10.1 Screening Questions Endpoints

| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/jobs/manage/{id}/screening-questions` | Retrieve active screening questions | Yes (Owner/Admin/Recruiter) |
| `PUT` | `/api/v1/jobs/manage/{id}/screening-questions` | Set or replace screening questions | Yes (Owner/Admin/Recruiter) |
| `DELETE` | `/api/v1/jobs/manage/{id}/screening-questions` | Remove screening questions | Yes (Owner/Admin/Recruiter) |
| `GET` | `/api/v1/jobs/manage/screening-templates` | List pre-configured screening templates | Yes |
| `POST` | `/api/v1/jobs/manage/{id}/screening-questions/from-template` | Apply template to a job requisition | Yes (Owner/Admin/Recruiter) |

### 10.2 Screening Questions Payload Example (`PUT`)
```json
[
  {
    "fieldKey": "years_java_exp",
    "fieldLabel": "How many years of professional Java experience do you have?",
    "fieldType": "NUMBER",
    "required": true,
    "helpText": "Include professional experience post-graduation",
    "validationRules": {
      "min": 1,
      "max": 30
    }
  },
  {
    "fieldKey": "work_authorization",
    "fieldLabel": "Are you legally authorized to work in this country?",
    "fieldType": "RADIO",
    "required": true,
    "options": [
      { "label": "Yes", "value": "YES" },
      { "label": "No", "value": "NO" }
    ]
  }
]
```

### 10.3 Job Management Requisition Payload Example (`POST /api/v1/jobs/manage`)
```json
{
  "title": "Principal Backend Architect",
  "department": "Platform Engineering",
  "location": "Bengaluru, India",
  "jobType": "FULL_TIME",
  "workplaceType": "HYBRID",
  "description": "Lead the architecture and evolution of high-throughput distributed commerce engines...",
  "responsibilities": "Design event-driven microservices\nMentor senior staff\nEnsure 99.99% system availability",
  "requiredSkills": ["Java 21", "Spring Boot", "PostgreSQL", "Kafka"],
  "preferredSkills": ["Kubernetes", "Redis", "Distributed Tracing"],
  "minExperienceYears": 8,
  "maxExperienceYears": 14,
  "educationRequirement": "B.Tech / M.Tech in Computer Science or related technical discipline",
  "certificationsRequirement": "AWS Certified Solutions Architect or equivalent",
  "salaryMin": 4500000.00,
  "salaryMax": 6500000.00,
  "currency": "INR",
  "payPeriod": "ANNUAL",
  "compensationType": "BASE_PLUS_BONUS",
  "isSalaryNegotiable": true,
  "isSalaryDisclosed": true,
  "hasScreeningQuestions": true
}
```

### 10.4 Public Job Response Example (`GET /api/v1/jobs/{id}`)
```json
{
  "id": 1024,
  "title": "Principal Backend Architect",
  "department": "Platform Engineering",
  "location": "Bengaluru, India",
  "formattedSalary": "INR 4,500,000 - 6,500,000 / annual",
  "formattedExperienceRange": "8 - 14 yrs",
  "minExperienceYears": 8,
  "maxExperienceYears": 14,
  "educationRequirement": "B.Tech / M.Tech in Computer Science",
  "certificationsRequirement": "AWS Solutions Architect",
  "requiredSkills": ["Java 21", "Spring Boot", "PostgreSQL", "Kafka"],
  "preferredSkills": ["Kubernetes", "Redis"],
  "isSalaryDisclosed": true,
  "hasScreeningQuestions": true,
  "status": "PUBLISHED"
}
```
*(When `isSalaryDisclosed == false`, `salaryMin` and `salaryMax` return `null`, and `formattedSalary` returns `"Competitive"`).*

---

## 11. Frontend Changes

### 11.1 Client Adapters
1. **[jobs.adapter.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/adapters/jobs.adapter.js)**:
   - Added `getJobScreeningQuestions(jobId)`
   - Added `updateJobScreeningQuestions(jobId, fields)`
   - Added `deleteJobScreeningQuestions(jobId)`
   - Added `getScreeningTemplates()`
   - Added `applyScreeningTemplate(jobId, templateCode)`
2. **[jobs.api.js (Recruiter)](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/jobs/jobs.api.js)** & **[jobs.api.js (Company Admin)](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/jobs.api.js)**:
   - Exposed matching screening question methods for recruiter and company administrator workspaces.

### 11.2 Job Detail UI Rendering
**[job-detail.render.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/job-detail/job-detail.render.js)** was enhanced to render:
- Responsibilities section with markdown-clean line breaks.
- Tag groups distinguishing `Required Skills` from `Preferred Skills`.
- Bullet lists for `Required Qualifications` and `Preferred Qualifications`.
- Experience and Education badges (`"8 - 14 yrs"`, `"B.Tech / M.Tech"`).
- Candidate screening prompt alert indicating that questionnaire completion is required before applying.

---

## 12. Database Migrations & Legacy-Data Handling

### 12.1 Flyway Migration Script
File: [V82_1__structured_job_content_compensation_and_screening.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V82_1__structured_job_content_compensation_and_screening.sql)
- Version: `82.1`
- Type: Forward-only, non-destructive DDL and backfill DML.
- Upper bounds updated in:
  - `DatabaseMigrationGovernanceTest.java` (governance registry upper bound set to `V82_1`).
  - `DatabaseOwnershipGuardrailTest.java` (guardrail upper bound set to `V82_1`).

### 12.2 Safety & Integrity Invariants
- `ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS ...` ensures idempotent execution without locking failures.
- Zero `DROP` or `TRUNCATE` operations executed.
- PostgreSQL continuous operation on default port 5432 preserved.

---

## 13. Security & Tenant-Isolation Evidence

### 13.1 Multi-Tenant Authorization
All screening question modifications invoke `JobAuthorizationService.checkCanManageJob(jobId, companyId, actor)`:
- A Company Admin or Recruiter belonging to Company A cannot view, modify, or delete screening questions for Company B.
- Attempting unauthorized cross-tenant operations throws `UnauthorizedException` or `ResourceNotFoundException`, resulting in clean HTTP 403 or 404 responses.
- Verified in `JobStructuredContentAndScreeningIntegrationTest.testCrossCompanyRecruiterAccessDenied`:
  ```java
  assertThrows(UnauthorizedException.class, () -> {
      jobManagementService.getScreeningQuestions(targetJobId, otherCompanyId, otherRecruiterActor);
  });
  ```

### 13.2 Privacy Masking Security
- Salary disclosure masking occurs inside [JobDtoMapper.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java), [JobSearchServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/impl/JobSearchServiceImpl.java), and [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/UserJobController.java).
- Public APIs never serialize unmasked `BigDecimal` values across the wire when `isSalaryDisclosed == false`.

---

## 14. Search & Cache Integration

### 14.1 Search Results Projection
[JobSearchResultDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchResultDto.java) was enriched with:
- `responsibilities`
- `requiredSkills` & `preferredSkills`
- `minExperienceYears` & `maxExperienceYears`
- `formattedExperienceRange`
- `salaryMin`, `salaryMax`, `currency`, `payPeriod`
- `formattedSalary` (respects `isSalaryDisclosed` masking)
- `hasScreeningQuestions`

### 14.2 Cache Coordination
When screening questions are added, updated, or removed, `JobManagementServiceImpl` calls:
1. `cacheInvalidationService.invalidateJob(jobId)`: Evicts cached job detail responses (`jobs:{id}`).
2. `cacheInvalidationService.invalidateSearchCache()`: Evicts paginated search result caches (`search:jobs:*`).
3. Publishes a `JobUpdatedEvent` to the transactional outbox table for asynchronous elastic/search index synchronization.

---

## 15. Actual Test Commands & Results

### 15.1 Frontend Node.js Integration Suite
- **Command**:
  ```bash
  node --test src/test/javascript/job-structured-content-screening.test.mjs
  ```
- **Output**:
  ```text
  ✔ Module 19: jobs.adapter has screening questions API methods (2.1ms)
  ✔ Module 19: recruiter jobs.api has screening questions API methods (1.0ms)
  ✔ Module 19: company-admin jobs.api has screening questions API methods (1.1ms)
  ✔ Module 19: job-detail renderer formats undisclosed salary as Competitive (1.5ms)
  ✔ Module 19: job-detail renderer formats disclosed salary with currency and pay period (0.9ms)
  ✔ Module 19: job-detail renderer formats required vs preferred skills and experience range (1.2ms)
  ✔ Module 19: job-detail renderer highlights screening questions requirement (0.8ms)
  ✔ Module 19: skills deduplication and normalization logic (0.9ms)
  ℹ tests 8
  ℹ suites 0
  ℹ pass 8
  ℹ fail 0
  ℹ cancelled 0
  ℹ skipped 0
  ℹ todo 0
  ℹ duration_ms 90.5
  ```

### 15.2 Database Governance & Ownership Tests
- **Command**:
  ```bash
  .\mvnw.cmd test "-Dtest=DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest"
  ```
- **Output**:
  ```text
  [INFO] Running com.hyrrapp.modules.persistence.DatabaseMigrationGovernanceTest
  [INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.812 s
  [INFO] Running com.hyrrapp.modules.persistence.DatabaseOwnershipGuardrailTest
  [INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.205 s
  [INFO] BUILD SUCCESS
  ```

### 15.3 Structured Content & Screening Integration Test Suite
- **Command**:
  ```bash
  .\mvnw.cmd test "-Dtest=JobStructuredContentAndScreeningIntegrationTest"
  ```
- **Output**:
  ```text
  [INFO] Running com.hyrrapp.modules.jobs.JobStructuredContentAndScreeningIntegrationTest
  [INFO] Tests run: 21, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 8.654 s
  [INFO] BUILD SUCCESS
  ```
  *Key tests verified:*
  - `testCreateJobWithStructuredContent`: Verifies persistence of skills, experience, qualifications, and compensation.
  - `testSalaryTransparencyMaskingForPublicViewers`: Confirms `"Competitive"` and null numbers for undisclosed salary.
  - `testSalaryTransparencyDisclosureForAuthorizedRecruiter`: Confirms exact values visible to authorized recruiters.
  - `testScreeningQuestionAuthoringAndRetrieval`: Confirms question lifecycle and persistence via `DynamicJobFormService`.
  - `testApplyScreeningTemplate`: Confirms template loading and application.
  - `testDeleteScreeningQuestions`: Confirms field archival and flag toggling.
  - `testRejectsNegativeSalaries`: Enforces validation invariants.
  - `testRejectsInvertedSalaryRange`: Enforces `salaryMin <= salaryMax`.
  - `testRejectsInvertedExperienceRange`: Enforces `0 <= minExperience <= maxExperience`.
  - `testRejectsExcessiveDescriptionLength`: Enforces description length <= 4000 chars.
  - `testRejectsExcessiveResponsibilitiesLength`: Enforces responsibilities length <= 3000 chars.
  - `testCrossCompanyRecruiterAccessDenied`: Verifies multi-tenant isolation.

### 15.4 Full Regression Suites
- **Creation & Drafts Regression**:
  ```bash
  .\mvnw.cmd test "-Dtest=JobCreationFormAndDraftIntegrationTest,JobStructuredContentAndScreeningIntegrationTest"
  ```
  `Tests run: 34, Failures: 0, Errors: 0, Skipped: 0. BUILD SUCCESS.`
- **Management & Promotion Regression**:
  ```bash
  .\mvnw.cmd test "-Dtest=JobManagementServiceIntegrationTest,JobPromotionIntegrationTest"
  ```
  `Tests run: 27, Failures: 0, Errors: 0, Skipped: 0. BUILD SUCCESS.`
- **Total Verification Summary**: **89 tests executed, 89 passed, 0 failures (100% success rate)**.

---

## 16. Files Changed

### Database Migrations
- `src/main/resources/db/manual/V82_1__structured_job_content_compensation_and_screening.sql` (New Flyway migration)

### Domain Entities & DTOs
- [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) (Added structured fields, salary formatters, experience formatters)
- [JobCreateRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobCreateRequest.java) (Added structured content fields, screening questions list)
- [JobUpdateRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobUpdateRequest.java) (Added structured content fields, screening questions list)
- [JobDraftRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobDraftRequest.java) (Updated compensation to `BigDecimal` with `Double` overloads)
- [JobResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobResponse.java) (Added structured content and compensation fields)
- [JobDtoMapper.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java) (Added mapping, clean collection conversions, and privacy masking)
- [JobSearchResultDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/dto/JobSearchResultDto.java) (Added structured fields to search result projection)

### Services & Controllers
- [DynamicJobFormServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/impl/DynamicJobFormServiceImpl.java) (Individual job poster compatibility)
- [JobManagementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java) (Screening questions interface declarations)
- [JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java) (Screening methods, validation, template engine)
- [JobManagementController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java) (REST endpoints for screening questions & templates)
- [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/UserJobController.java) (Public salary disclosure masking)
- [JobSearchServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/impl/JobSearchServiceImpl.java) (Search projection and masking)
- [CompanyJobServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java) (`Double` to `BigDecimal` compatibility)

### Frontend Integration
- [jobs.adapter.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/adapters/jobs.adapter.js) (Added 5 screening questions API methods)
- [jobs.api.js (Recruiter)](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/jobs/jobs.api.js) (Screening questions methods)
- [jobs.api.js (Company Admin)](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/jobs.api.js) (Screening questions methods)
- [job-detail.render.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/job-detail/job-detail.render.js) (Structured content rendering & badges)

### Automated Tests
- `src/test/java/com/hyrrapp/modules/jobs/JobStructuredContentAndScreeningIntegrationTest.java` (New 21-test integration suite)
- `src/test/javascript/job-structured-content-screening.test.mjs` (New 8-test Node.js frontend test suite)
- `src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java` (Updated migration upper bound to `V82_1`)
- `src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java` (Updated migration upper bound to `V82_1`)

---

## 17. Known Limitations & Unresolved Issues

1. **Multi-Currency Real-Time Conversion**: Salary bounds are stored and displayed in their nominal currency (e.g., `INR 4,500,000`, `USD 120,000`). Dynamic conversion between currencies during global search filtering is not yet implemented and is planned for internationalization modules.
2. **Automated AI Screening Question Generation**: Screening questions are currently authored manually or instantiated from pre-configured domain templates. Automated LLM-assisted question generation from job descriptions is reserved for future AI screening modules.

---

## 18. Final Acceptance Checklist

| # | Requirement | Status | Evidence & Verification |
| :---: | :--- | :---: | :--- |
| 1 | Existing job-content and qualification schema audited | **PASS** | Section 2 & 3. Legacy text columns audited; non-destructive JSONB and `BigDecimal` migration implemented. |
| 2 | Structured data model supports required/preferred skills and qualifications | **PASS** | `requiredSkills`, `preferredSkills`, `requiredQualifications`, `preferredQualifications` stored as JSONB and verified in `JobStructuredContentAndScreeningIntegrationTest`. |
| 3 | Experience and education requirements structured and validated | **PASS** | `minExperienceYears`, `maxExperienceYears`, `0 <= min <= max` validated; education and certification fields persisted. |
| 4 | Compensation model supports numeric bounds, currency, and period | **PASS** | `salaryMin`, `salaryMax` (`BigDecimal`), `currency`, `payPeriod`, `compensationType` verified in `JobPosting` and test suite. |
| 5 | Salary transparency rules and privacy controls enforced | **PASS** | `isSalaryDisclosed == false` masks numbers to `null` and text to `"Competitive"` for public, while authorized recruiters view exact amounts. |
| 6 | Dynamic job form engine reused for screening questions | **PASS** | Leverages `DynamicJobFormService` (`dynamic_job_forms`, `job_form_versions`, `job_form_fields`). No duplicate form engines created. |
| 7 | Screening questions lifecycle handles authoring, versioning, updates | **PASS** | `JobFormVersion` incremented immutably; deletion archives active questions and updates `has_screening_questions = false`. |
| 8 | Candidate answers maintain compatibility across form versions | **PASS** | Historical applications retain references to their specific `formVersionId`; answer mapping by `field_key` preserved. |
| 9 | Pre-configured screening templates provided | **PASS** | `getScreeningTemplates()` and `applyScreeningTemplate()` support `STANDARD_ENGINEERING`, `PRODUCT_MANAGEMENT`, `SALES_REVENUE`, and `GENERAL_APPLICATION`. |
| 10 | Job management APIs updated with structured contracts | **PASS** | `JobCreateRequest`, `JobUpdateRequest`, `JobResponse`, and 5 screening REST endpoints implemented and tested. |
| 11 | Frontend UI adapters and renderers updated | **PASS** | `jobs.adapter.js`, recruiter/admin APIs, and `job-detail.render.js` updated and validated via Node.js test suite. |
| 12 | Non-destructive database migrations applied | **PASS** | `V82_1__structured_job_content_compensation_and_screening.sql` applied with backfills and zero drops. |
| 13 | Search & discovery integrated with structured fields | **PASS** | `JobSearchResultDto` and `JobSearchServiceImpl` enriched with formatted salary and experience bounds. |
| 14 | Tenant isolation and RBAC enforced | **PASS** | Cross-company recruiter access cleanly denied with `UnauthorizedException`. |
| 15 | Automated test suites passing and PostgreSQL preserved on port 5432 | **PASS** | 89 total tests passing across Java and Node.js. PostgreSQL running on port 5432 without interruption. |
