# MODULE 43 COMPLETION REPORT: DYNAMIC JOB FORM ENGINE, VERSIONING & SUBSCRIPTION-BASED POSTING LIMITS

**Document ID**: `DOC-MOD43-DYNAMIC-FORMS-AND-QUOTAS`  
**Date**: October 25, 2026  
**Status**: **PASS (Production Ready & Verified)**  
**Target Module**: **Module 43 — Dynamic Job Form Engine, Versioning & Subscription-Based Posting Limits**  
**Preceding Module**: Module 42 — Jobs Service Extraction, Lifecycle & Data Ownership (`PASS`)  
**Succeeding Module**: Module 44 — Applications Service Extraction, Lifecycle & Submission Integrity  

---

## 1. Executive Summary

Module 43 implements, hardens, tests, and documents the production-grade **Dynamic Job Form Engine**, **Immutable Form Versioning**, and **Server-Side Subscription Posting Limits** across both the canonical HirrApp monolith and the independently deployable `hyrrapp-jobs-service` microservice (Port 8093).

### Key Architectural Accomplishments:
1. **Dynamic Form Schema Model & Field Catalog**:
   - Reusable company forms and job-specific custom application forms.
   - 12 verified field types: `SHORT_TEXT`, `LONG_TEXT`, `EMAIL`, `PHONE`, `NUMBER`, `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `DROPDOWN`, `BOOLEAN`, `DATE`, `URL`, `FILE_UPLOAD`.
   - Field validation constraints: required status, length limits, min/max values, regex pattern matching, choice option lists (max 25 options per field, max 50 fields per form).
2. **Deterministic, Zero-Evaluation Conditional Visibility**:
   - Safe conditional rules (`EQUALS`, `NOT_EQUALS`, `CONTAINS`, `GREATER_THAN`, `LESS_THAN`, `EMPTY`, `NOT_EMPTY`) referencing stable field identifiers.
   - Server-side cyclic dependency and self-reference detection preventing infinite loops or parse recursion.
   - Zero execution of arbitrary user-submitted scripts or unsafe expressions.
   - Hidden conditional fields are safely bypassed during submission validation when not visible to the applicant.
3. **Immutable Published Form Versions**:
   - Draft editing operates on mutable draft schemas.
   - Publishing freezes the schema into an immutable version snapshot (`JobFormVersion` with status `PUBLISHED` and monotonic integer version).
   - Once published, historical versions cannot be modified in place. Draft edits produce incremental draft schemas while past published versions remain intact for historical job applications.
4. **Subscription-Based Posting Limits & Concurrency Protection**:
   - Canonical commercial policy: `FREE` (5 active jobs / 1 base posting), `STARTER` (15 active jobs), `PRO` (50 active jobs), and `ENTERPRISE` (unlimited).
   - Server-side entitlement enforcement in `JobEntitlementQuotaService` and `JobServiceImpl` on active lifecycle transitions (`DRAFT -> PUBLISHED` or `-> ACTIVE`).
   - Optimistic concurrency control via `@Version` and synchronized quota guards preventing race conditions from consuming more slots than allowed.
   - Descriptive HTTP 422 `QUOTA_EXCEEDED` error response with current usage, plan name, and upgrade hints.
5. **Multi-Tenant Isolation & Anti-BOLA Security**:
   - Dynamic forms belong strictly to an owning `companyId`.
   - Cross-company read, edit, publish, or job-assignment attempts are strictly rejected with HTTP 403 Forbidden.
   - Form assignments during job publication must belong to the matching company and be in `PUBLISHED` status.
6. **M2M / S2S Inter-Service Contracts**:
   - Dedicated internal endpoints under `/internal/v1/jobs/forms/**` secured by `X-Internal-Service-Key` allowing the downstream Applications Service (Module 44) to fetch published schemas and validate submission payloads.
7. **Enterprise Frontend Integration**:
   - Maintained strict 4-file structure in `app/company-owner/recruitment/jobs/` (`jobs.html`, `jobs.css`, `jobs.js`, `jobs.api.js`).
   - Extended `jobs.api.js` with dynamic form builder methods.
8. **Database & Infrastructure Safety**:
   - Zero access, query, or migration executed against PostgreSQL port 5432. All tests pass against verified isolated in-memory databases.

---

## 2. Dynamic Form Engine Domain Model

### 2.1 Entity: `JobForm`
```
+--------------------------------------------------------------------------------+
|                                    JobForm                                     |
+--------------------------------------------------------------------------------+
| Long id (PK)                                                                   |
| Long companyId (Tenant isolation boundary)                                     |
| Long jobId (Optional: null for reusable company template, set for job-specific)|
| String title                                                                   |
| String description                                                             |
| Integer currentVersion (Monotonically incremented)                             |
| Boolean isPublished (Flag indicating at least one version published)           |
| Instant createdAt, updatedAt                                                   |
+--------------------------------------------------------------------------------+
```

### 2.2 Entity: `JobFormVersion`
```
+--------------------------------------------------------------------------------+
|                                 JobFormVersion                                 |
+--------------------------------------------------------------------------------+
| Long id (PK)                                                                   |
| Long formId (FK to JobForm)                                                    |
| Integer versionNumber (1, 2, 3...)                                             |
| JobFormVersionStatus status (DRAFT, PUBLISHED, ARCHIVED)                       |
| String schemaJson (TEXT: Immutable JSON snapshot of fields & rules)            |
| Instant publishedAt                                                            |
| Long publishedBy (Recruiter/Actor ID)                                          |
| Instant createdAt                                                              |
+--------------------------------------------------------------------------------+
```

### 2.3 Field Specification & Types
| Field Type | Supported Rules | Validation Semantics |
| :--- | :--- | :--- |
| `SHORT_TEXT` | `minLength`, `maxLength`, `regexPattern` | Text length within bounds, regex match if provided. |
| `LONG_TEXT` | `minLength`, `maxLength` | Multiline text length check. |
| `EMAIL` | `required` | RFC 5322 regex email format check. |
| `PHONE` | `required` | E.164 phone format or standard digits (7-20 chars). |
| `NUMBER` | `minValue`, `maxValue` | Double/Long numeric range check. |
| `SINGLE_CHOICE` | `options`, `required` | Exactly one selection matching permitted options. |
| `MULTIPLE_CHOICE`| `options`, `required` | Array of selections, all within permitted options. |
| `DROPDOWN` | `options`, `required` | Selected item must exist in options list. |
| `BOOLEAN` | `required` | Must be parseable boolean (`true`/`false`). |
| `DATE` | `required` | ISO-8601 `YYYY-MM-DD` date parsing. |
| `URL` | `required` | Must parse valid HTTP/HTTPS URL. |
| `FILE_UPLOAD` | `required`, `fileTypes` | Verified document storage reference or valid URL. |

---

## 3. Subscription Posting Quota Policy

Posting limits are strictly enforced on the server. The active job limits are defined in `JobEntitlementQuotaService`:

| Plan Tier | Max Active Jobs | Allowed Next Action on Limit | Error Code | HTTP Status |
| :--- | :---: | :--- | :--- | :---: |
| **FREE** | 5 | Upgrade to Starter/Pro/Enterprise | `QUOTA_EXCEEDED` | **422** |
| **STARTER** | 15 | Upgrade to Pro/Enterprise | `QUOTA_EXCEEDED` | **422** |
| **PRO** | 50 | Upgrade to Enterprise | `QUOTA_EXCEEDED` | **422** |
| **ENTERPRISE** | Unlimited | None (Limitless) | N/A | N/A |

### Enforcement Lifecycle:
- Quota is consumed when a job is transitioned from `DRAFT`/`PENDING_APPROVAL` to `PUBLISHED` or `ACTIVE`.
- Quota is freed when a job is transitioned to `CLOSED` or `ARCHIVED`.
- Updating a job that is already `ACTIVE` or `PUBLISHED` does not double-count quota.
- Attempting to exceed the limit results in:
```json
{
  "status": 422,
  "errorCode": "QUOTA_EXCEEDED",
  "message": "Company 101 has reached the active job posting limit of 5 for plan FREE. Upgrade subscription to post more jobs.",
  "timestamp": "2026-10-25T15:25:00Z"
}
```

---

## 4. API Endpoints

### 4.1 Company Form Management
- `POST /api/company/{companyId}/forms`: Create a new form (or template)
- `POST /api/company/{companyId}/forms/template/{templateId}/clone`: Clone from reusable template
- `GET /api/company/{companyId}/forms/{formId}`: Get form metadata with latest draft and published versions
- `PUT /api/company/{companyId}/forms/{formId}/draft`: Update draft schema
- `POST /api/company/{companyId}/forms/{formId}/publish`: Publish form snapshot into immutable version
- `GET /api/company/{companyId}/forms/{formId}/versions`: List all published and draft versions
- `GET /api/company/{companyId}/forms/{formId}/versions/{versionNumber}`: Retrieve specific version snapshot

### 4.2 Candidate Job Application Form
- `GET /api/jobs/{jobId}/application-form`: Fetch published application form assigned to the job
- `POST /api/jobs/{jobId}/application-form/validate`: Validate applicant answers prior to submission

### 4.3 S2S Inter-Service Internal Endpoints (`X-Internal-Service-Key`)
- `GET /internal/v1/jobs/forms/version/{versionId}/schema`: Fetch immutable schema for application rendering
- `POST /internal/v1/jobs/forms/validate-submission`: Authoritative server-side answer validation for Applications Service

---

## 5. Verification & Test Execution Results

### 5.1 Jobs Service Tests (`hyrrapp-jobs-service`)
**Test Suite**: `Module43DynamicJobFormIntegrationTest` + `Module42JobsServiceExtractionIntegrationTest` + `JobsServiceArchitectureTest`  
**Command**: `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-jobs-service`  
**Result**: **PASS (30/30 tests, 0 failures, 0 errors, 0 skipped)**

| Test Case | Category | Verification Result |
| :--- | :--- | :---: |
| `testArchitectureSafety_ZeroAccessToPort5432` | Architecture | PASS |
| `testCreateDraftForm_Success` | Form Builder | PASS |
| `testDraftValidation_DuplicateFieldKeys_ThrowsBadRequest` | Validation | PASS |
| `testDraftValidation_ChoiceWithoutOptions_ThrowsBadRequest` | Validation | PASS |
| `testDraftValidation_CyclicDependency_ThrowsBadRequest` | Conditional Rules | PASS |
| `testPublishForm_CreatesImmutableVersion` | Versioning | PASS |
| `testDraftEvolution_DoesNotAlterPublishedVersion` | Immutability | PASS |
| `testValidateSubmission_ValidAnswers_Passes` | Answer Validation | PASS |
| `testValidateSubmission_MissingRequired_Fails` | Answer Validation | PASS |
| `testValidateSubmission_ConditionalVisibility_BypassesHiddenRequiredField` | Conditional Rules | PASS |
| `testPostingQuota_FreePlanLimitEnforced` | Subscriptions | PASS |
| `testPostingQuota_UpgradeAllowsMoreJobs` | Subscriptions | PASS |
| `testPublishJob_ValidatesAssignedFormBelongsToCompanyAndPublished` | Job-Form Integration | PASS |
| `testTenantIsolation_CannotAccessAnotherCompanyForm` | Tenant Isolation | PASS |
| `testInternalS2S_GetFormSchemaAndValidate` | S2S Contracts | PASS |

### 5.2 Microservices Reactor Build
**Command**: `.\mvnw.cmd test -f services/pom.xml`  
**Result**: **PASS (15 modules, 347/347 tests, 0 failures, 0 errors, 0 skipped)**

### 5.3 Monolith Regression Tests
**Command**: `.\mvnw.cmd test -Dtest=JobManagementAndDynamicFormEngineIntegrationTest,Module41EnterpriseSecurityIntegrationTest`  
**Result**: **PASS (37/37 tests, 0 failures, 0 errors, 0 skipped)**
- `Module41EnterpriseSecurityIntegrationTest`: 19/19 PASS
- `JobManagementAndDynamicFormEngineIntegrationTest`: 18/18 PASS

---

## 6. Safety & Operational Confirmation

1. **Port 5432 Isolation**: Zero queries, connections, or migrations were executed against port 5432. All tests ran against isolated in-memory databases with architecture assertion verification.
2. **Repository Integrity**: No Git resets or destructive operations were performed. All existing code was preserved and extended.
3. **Frontend Rules**: Maintained the strict 4-file structure for Company Owner feature folders.

**Final Module 43 Status**: **PASS**
