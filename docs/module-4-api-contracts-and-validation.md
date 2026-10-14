# HirrApp — Module 4: Verification API Contracts, DTOs & Validation Architecture

## Executive Architecture Summary

Module 4 establishes the enterprise API contract and validation layer for HirrApp's Company Verification System. It bridges the gap between Company Owner onboarding, Super Admin review workspaces, and the underlying state machine/persistence foundations established in Modules 1–3.

All APIs strictly uphold:
- **Dual Path Versioning & Backward Compatibility**: Dual routing on `/api/v1/company-verification/**` and `/api/company-verification/**`.
- **Authoritative Server-Side Security**: Company ID ownership is resolved strictly through authenticated JWT principals and active `CompanyMember` database records. Client-supplied query/body parameters never grant access.
- **Data Protection & Note Scrubbing**: Reviewer internal audit notes are scrubbed from company-facing responses, eliminating information leaks.
- **Multi-Jurisdiction Validation**: Specialized domain validation supporting India (CIN/LLPIN, 15-digit GSTIN), United States (EIN `XX-XXXXXXX`), and international alphanumeric formats.
- **Strict 4-File Frontend Rule**: Preserved in `src/main/resources/static/app/company-owner/verification/` (`verification.html`, `verification.css`, `verification.js`, `verification.api.js`).

---

## 1. Repository Audit Inventory

| Component / Layer | Status in Repo | Classification | Audit Findings & Integration Action |
|:---|:---|:---:|:---|
| **Spring Boot & Java 21** | 3.5.x on OpenJDK 21 | A | Baseline is active; records and Jakarta validation utilized seamlessly. |
| **Exception Handling** | `GlobalExceptionHandler.java` | A | Reused existing handler; returns RFC 9457 / standard envelope with `fieldErrors` map. |
| **Security & Auth** | `SecurityConfig.java`, JWT | B | Added `/api/v1/company-verification/**` alongside `/api/company-verification/**`. |
| **Workflow State Machine** | `VerificationStateMachineService` | A | Injected to handle stage execution, prerequisite enforcement, and state transitions. |
| **PostgreSQL Repositories** | `VerificationStageRepository`, etc. | B | Added `findByVerificationCaseIdAndStageKey` and `existsByVerificationCaseId` for robust lookups. |
| **OpenAPI / Swagger Catalog** | `ApiDocsServiceImpl.java` | B | Extended with endpoint catalog items 29 through 34 for Module 4 contracts. |
| **Company Owner UI** | `app/company-owner/verification/` | B | Extended `verification.api.js` while strictly respecting the 4-file constraint. |

---

## 2. API Contract Inventory

### Company Owner Endpoints (`ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`)

| Method | Endpoint | Request DTO | Response DTO | Status | Description |
|:---|:---|:---|:---|:---:|:---|
| `GET` | `/api/v1/company-verification/overview` | *None* | `VerificationOverviewResponse` | `200` | Retrieves sanitized case overview, stage progress, and completion %. Scrubbed of internal reviewer notes. |
| `GET` | `/api/v1/company-verification/stages` | *None* | `List<StageExecutionDto>` | `200` | Returns ordered verification stages with execution states and field metadata. |
| `GET` | `/api/v1/company-verification/stages/{stageKey}/requirements` | *None* | `VerificationStageRequirementResponse` | `200` | Returns stage prerequisites, required input fields, required evidence categories, and instructions. |
| `GET` | `/api/v1/company-verification/company-info` | *None* | `CompanyInformationResponse` | `200` | Retrieves current legal registration and contact information for the verified company. |
| `PUT` | `/api/v1/company-verification/company-info` | `CompanyInformationUpdateRequest` | `CompanyInformationResponse` | `200` | Updates legal profile with country-specific syntax and URL safety checks. |
| `POST` | `/api/v1/company-verification/stages/{stageKey}/submit` | `StageSubmissionRequest` | `StageSubmissionResponse` | `200` | Submits stage payload. Authoritative prerequisite validation rejects submissions if previous stages are incomplete. |
| `GET` | `/api/v1/company-verification/corrections` | *None* | `List<CorrectionRequirementsResponse>` | `200` | Returns outstanding reviewer correction directives and requested modification fields. |
| `GET` | `/api/v1/company-verification/evidence` | *None* | `List<EvidenceMetadataResponse>` | `200` | Returns uploaded evidence metadata (size, checksum, status) without exposing internal paths. |
| `GET` | `/api/v1/company-verification/history` | *None* | `List<VerificationHistoryResponse>` | `200` | Returns chronological audit log of stage actions and reviewer decisions. |

### Super Admin Reviewer Endpoints (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`)

| Method | Endpoint | Request DTO | Response DTO | Status | Description |
|:---|:---|:---|:---|:---:|:---|
| `GET` | `/api/v1/company-verification/review/cases` | Query Params (`status`, `page`, `size`, `sort`) | `Page<ActiveWorkflowCaseDto>` | `200` | Paginated search of verification cases with SQL-injection-safe whitelist sorting. |
| `POST` | `/api/v1/company-verification/review/cases/{caseId}/stages/{stageKey}/decision` | `StageDecisionRequest` | `StageExecutionDto` | `200` | Records reviewer decision (`APPROVE_STAGE`, `REQUEST_CORRECTIONS`, `REJECT_STAGE`). Enforces mandatory reasons. |
| `POST` | `/api/v1/company-verification/review/cases/{caseId}/clarification` | `ClarificationRequest` | `Map<String, Object>` | `200` | Dispatches clarification directive to the company owner for ambiguous submissions. |

---

## 3. Implementation Summary

### Files Created
- `com.hyrrapp.modules.company.dto.VerificationOverviewResponse`: Clean overview with sanitized stages and percentage.
- `com.hyrrapp.modules.company.dto.VerificationStageRequirementResponse`: Prerequisite mapping and field requirement schema.
- `com.hyrrapp.modules.company.dto.CompanyInformationUpdateRequest`: Jakarta-annotated legal update request.
- `com.hyrrapp.modules.company.dto.CompanyInformationResponse`: Sanitized legal company profile response.
- `com.hyrrapp.modules.company.dto.StageSubmissionRequest`: Stage submission with mandatory declaration flag.
- `com.hyrrapp.modules.company.dto.StageSubmissionResponse`: Immediate submission outcome and status.
- `com.hyrrapp.modules.company.dto.CorrectionRequirementsResponse`: Reviewer directives for stage corrections.
- `com.hyrrapp.modules.company.dto.StageDecisionRequest`: Reviewer decision payload with reason validation.
- `com.hyrrapp.modules.company.dto.ClarificationRequest`: Clarification message with category and affected fields.
- `com.hyrrapp.modules.company.dto.EvidenceMetadataResponse`: Document metadata with formatted size and checksums.
- `com.hyrrapp.modules.company.dto.VerificationHistoryResponse`: Audited event timeline with actor information.
- `com.hyrrapp.modules.company.validation.CompanyVerificationValidator`: Domain validator for tax IDs, CINs, URLs, pagination, documents, and reviewer actions.
- `com.hyrrapp.modules.company.service.CompanyVerificationContractService`: Service interface.
- `com.hyrrapp.modules.company.service.impl.CompanyVerificationContractServiceImpl`: Implementation of contract operations.
- `src/test/java/com/hyrrapp/modules/company/validation/CompanyVerificationValidationTest`: 14 unit tests for validator.
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationContractTest`: 14 MockMvc integration tests for all contract endpoints.

### Files Modified
- `com.hyrrapp.modules.company.controller.CompanyVerificationController`: Added `/api/v1` routes and all contract endpoints.
- `com.hyrrapp.modules.company.repository.VerificationStageRepository`: Added `findByVerificationCaseIdAndStageKey` and `existsByVerificationCaseId`.
- `com.hyrrapp.config.security.SecurityConfig`: Authorized `/api/v1/company-verification/**`.
- `com.hyrrapp.modules.apidocs.service.impl.ApiDocsServiceImpl`: Cataloged endpoints 29–34.
- `src/main/resources/static/app/company-owner/verification/verification.api.js`: Added 8 new API client methods.

---

## 4. Multi-Layer Validation Architecture

```mermaid
graph TD
    A[Client HTTP Request] --> B[Spring Security JWT Filter]
    B --> C[Jakarta Bean Validation @Valid]
    C -->|Fails| D[GlobalExceptionHandler -> 400 Bad Request]
    C -->|Passes| E[CompanyVerificationValidator]
    E --> F{Domain Checks}
    F -->|India CIN/GSTIN, US EIN| G[Jurisdiction Validation]
    F -->|SSRF Prevention| H[Safe URL Validation]
    F -->|Path Traversal & MIME| I[Document Metadata Validation]
    F -->|Prerequisite Stages| J[State Machine Prerequisites]
    F -->|Reviewer Decisions| K[Reviewer Action & Reason Validation]
    G & H & I & J & K -->|Violation| D
    G & H & I & J & K -->|Valid| L[CompanyVerificationContractService]
    L --> M[PostgreSQL Persistence & Audit Event]
    M --> N[Sanitized DTO Response]
```

### 1. Bean Validation (`@Valid`)
- `@NotBlank`, `@Size(max = 255)`, `@Email` on legal updates.
- `@AssertTrue(message = "You must confirm that all submitted details and documents are true and accurate")` on `declarationAccepted`.
- `@Min(10)`, `@Max(2000)` on reviewer clarification and rejection reasons.

### 2. Domain Validation (`CompanyVerificationValidator`)
- **CIN / LLPIN (India)**: RegEx `^[LUu][0-9]{5}[A-Za-z]{2}[0-9]{4}[A-Za-z]{3}[0-9]{6}$` or `^[A-Za-z]{3}-[0-9]{4}$`.
- **GSTIN (India)**: 15-character statutory format `^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$`.
- **EIN (US)**: `^[0-9]{2}-?[0-9]{7}$`.
- **Safe Website URL**: Must use `http`/`https`, have valid host, and reject loopbacks/private IP spaces (`localhost`, `127.0.0.1`, `::1`).
- **Reviewer Action**: Mandatory explanation/reason required on `REJECT_STAGE` and `REQUEST_CORRECTIONS`.
- **Document Metadata**: Rejects filename path traversal (`..`, `/`, `\`), enforces allowed extension/MIME types (PDF, PNG, JPG), enforces 15MB limit.

---

## 5. Security Summary & Cross-Tenant Isolation

1. **Company Ownership Determination**:
   ```java
   Long effectiveCompanyId;
   if (isPlatformAdmin(user)) {
       effectiveCompanyId = companyId != null ? companyId : resolveCompanyIdForUser(user);
   } else {
       Long userCompanyId = resolveCompanyIdForUser(user);
       if (companyId != null && !companyId.equals(userCompanyId)) {
           throw new AccessDeniedException("Access denied: You do not have permission to access company " + companyId);
       }
       effectiveCompanyId = userCompanyId;
   }
   ```
2. **Reviewer Boundary Protection**:
   All `/review/**` endpoints are guarded by `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`. Company owners attempting to access or post decisions receive `403 Forbidden`.
3. **Internal Note Scrubbing**:
   In `VerificationOverviewResponse` and `StageExecutionDto`, internal notes are serialized as `null` when requested by company users, preventing leak of internal compliance remarks.

---

## 6. Test Execution Results

### Validation Tests (`CompanyVerificationValidationTest`)
```
[INFO] Running Module 4: Company Verification DTO & Domain Validation Tests
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.093 s
```
1. `testCompanyInfo_ValidIndianCompany_Passes` — PASSED
2. `testCompanyInfo_ValidUSCompany_Passes` — PASSED
3. `testCompanyInfo_BlankLegalName_ThrowsValidationException` — PASSED
4. `testCompanyInfo_InvalidIndianCIN_ThrowsValidationException` — PASSED
5. `testCompanyInfo_InvalidGSTIN_ThrowsValidationException` — PASSED
6. `testCompanyInfo_UnsafeUrl_ThrowsValidationException` — PASSED
7. `testStageSubmission_DeclarationNotAccepted_ThrowsValidationException` — PASSED
8. `testStageSubmission_MissingRequiredFields_ThrowsValidationException` — PASSED
9. `testStageSubmission_InsufficientEvidence_ThrowsValidationException` — PASSED
10. `testReviewerDecision_RejectWithoutReason_ThrowsValidationException` — PASSED
11. `testReviewerDecision_CorrectionsWithoutExplanation_ThrowsValidationException` — PASSED
12. `testPagination_InvalidPageAndSize_NormalizesOrThrows` — PASSED
13. `testDocumentMetadata_Valid_Passes` — PASSED
14. `testDocumentMetadata_PathTraversal_ThrowsValidationException` — PASSED

### API Contract & Security Tests (`CompanyVerificationContractTest`)
```
[INFO] Running Module 4: Verification API Contracts & Security Boundaries Test
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 38.30 s
```
1. `GET /api/v1/company-verification/overview: returns sanitized overview and stages` — PASSED
2. `Backward Compatibility: GET /api/company-verification/overview also succeeds` — PASSED
3. `GET /api/v1/company-verification/stages: returns complete stage list` — PASSED
4. `GET /api/v1/company-verification/stages/{stageKey}/requirements: returns requirements schema` — PASSED
5. `GET /api/v1/company-verification/company-info: returns legal profile` — PASSED
6. `PUT /api/v1/company-verification/company-info: updates legal profile with valid payload` — PASSED
7. `PUT /api/v1/company-verification/company-info: returns 400 with fieldErrors when legalName is blank` — PASSED
8. `POST /api/v1/company-verification/stages/{stageKey}/submit: succeeds when declaration is accepted` — PASSED
9. `POST /api/v1/company-verification/stages/{stageKey}/submit: returns 400 when declarationAccepted is false` — PASSED
10. `Cross-Tenant Isolation: Tenant A cannot access Tenant B's case using companyId parameter (403)` — PASSED
11. `Reviewer Boundary: Company Owner cannot submit reviewer decisions (403)` — PASSED
12. `Admin Access: Super Admin can record reviewer decisions (200)` — PASSED
13. `Reviewer Decision Validation: Admin cannot reject stage without reason (400)` — PASSED
14. `Authentication: Unauthenticated request returns 401 Unauthorized` — PASSED

**Total Module 4 Tests**: **28 run, 28 passed, 0 failures, 0 errors**.
**Regression Tests (Modules 1–3)**: **16 run, 16 passed, 0 failures, 0 errors**.

---

## 7. API Examples

### Update Company Information
`PUT /api/v1/company-verification/company-info`
```json
{
  "legalName": "Acme Technologies Private Limited",
  "displayName": "Acme Tech",
  "businessRegistrationNumber": "U72200KA2021PTC145892",
  "companyType": "PRIVATE_LIMITED",
  "country": "India",
  "stateOrRegion": "Karnataka",
  "city": "Bengaluru",
  "businessAddress": "42 Tech Park, Outer Ring Road, Bengaluru 560103",
  "postalCode": "560103",
  "contactEmail": "compliance@acmetech.com",
  "contactPhone": "+91 9876543210",
  "websiteUrl": "https://www.acmetech.com",
  "taxId": "29AAAAA0000A1Z5",
  "description": "Enterprise cloud recruitment and talent analytics platform"
}
```

### Submit Verification Stage
`POST /api/v1/company-verification/stages/COMPANY_IDENTITY/submit`
```json
{
  "stageKey": "COMPANY_IDENTITY",
  "declarationAccepted": true,
  "submissionNotes": "Uploaded Certificate of Incorporation and updated MCA registration number.",
  "stageData": {
    "legalName": "Acme Technologies Private Limited",
    "incorporationDate": "2021-06-15",
    "cin": "U72200KA2021PTC145892",
    "tradeName": "Acme Tech"
  }
}
```

---

## 8. Module 5 Handoff Guide

### Target: MODULE 5 — Company Registration & Verification Case Creation

1. **Existing Registration APIs**:
   - `AuthController.java` and `CompanyRegistrationService` handle initial user sign-up and bare `Company` record generation.
2. **Ready Case-Creation Contracts**:
   - `VerificationStateMachineService.getActiveWorkflowForCompany(companyId, userEmail)` automatically provisions a new `CompanyVerificationCase` linked to the active published workflow if none exists.
3. **Reusable Validations**:
   - `CompanyVerificationValidator.validateCompanyInformation()` and `validateDocumentMetadata()` can be directly called by the registration flow.
4. **Integration Points for Module 5**:
   - Connect the post-registration event listener so that when a company is registered, its default verification case and stages are seeded eagerly.
   - Maintain the dual-endpoint routing pattern (`/api/v1/...` and `/api/...`) for registration endpoints.
