# Module 2: Implementation Handoff
## Verification Workflow State Machine & Stage Configuration

**Target Module:** Module 2  
**Handoff From:** Module 1: Company Verification Domain Architecture & Existing Codebase Audit  
**Author:** Principal Software Architect  
**Audience:** Senior Backend & Frontend Engineers executing Module 2

---

### 1. Scope & Objective of Module 2
Module 2 is responsible for implementing the formal **Verification Workflow State Machine** and **Stage Configuration Engine**.
It takes the architectural boundaries, contracts, and canonical 6-stage catalog established in Module 1 and implements dynamic progression rules, prerequisite checks, stage status transitions, and case initialization.

---

### 2. Architectural Decisions Established in Module 1

1. **Authoritative Case Entity:** `CompanyVerificationCase` (Table: `company_verification_cases`) is the primary aggregate root for verification instances.
2. **Canonical 6-Stage Progression:**
   - Stage 1: `REGISTRATION` (Required)
   - Stage 2: `COMPANY_INFORMATION` (Required)
   - Stage 3: `BUSINESS_PROFILE` (Required)
   - Stage 4: `DOCUMENT_VERIFICATION` (Required)
   - Stage 5: `DOMAIN_VERIFICATION` (Required)
   - Stage 6: `FINAL_REVIEW` (Required)
3. **Stage Table:** `verification_stages` (Table: `verification_stages`) tracks per-stage state (`PENDING`, `IN_PROGRESS`, `SUBMITTED`, `APPROVED`, `REJECTED`, `ACTION_REQUIRED`) and JSON payload data (`stage_data`).
4. **Access Control:** All operations must respect `CompanyAccessPolicyService` multi-tenant membership checks.
5. **Anti-Self-Approval Default:** Case adjudication cannot be triggered by company members.

---

### 3. Reusable Assets Ready for Module 2

| Asset | Location / Identifier | How to Reuse in Module 2 |
| :--- | :--- | :--- |
| **Stage Catalog DTO** | `com.hyrrapp.modules.company.dto.VerificationStageCatalogDto` | Use as configuration baseline for stage sequence and metadata. |
| **Access Policy Engine** | `com.hyrrapp.modules.company.service.CompanyAccessPolicyService` | Query policy when determining if company can advance stages or if actions are locked. |
| **Workflow Engine Baseline** | `com.hyrrapp.modules.company.service.impl.CompanyWorkflowEngineService` | Extend or adapt this service with Spring State Machine or custom state transitions. |
| **Audit Repository** | `com.hyrrapp.modules.company.repository.VerificationAuditRepository` | Log every state transition event using `VerificationAuditEvent`. |
| **Frontend API Layer** | `src/main/resources/static/app/company-owner/verification/verification.api.js` | Contains standard JWT Bearer token retrieval and fetch wrappers. |

---

### 4. Implementation Steps for Module 2

1. **State Machine Definition:**
   - Formalize valid transitions for `CompanyVerificationCase.status`:
     - `DRAFT` -> `SUBMITTED`
     - `SUBMITTED` -> `UNDER_REVIEW`
     - `UNDER_REVIEW` -> `ACTION_REQUIRED` / `APPROVED` / `REJECTED`
     - `ACTION_REQUIRED` -> `SUBMITTED`
     - `APPROVED` -> `SUSPENDED` (Administrative override)
   - Disallow invalid transitions (e.g. `DRAFT` directly to `APPROVED`).
2. **Stage Progression Validator:**
   - Ensure Stage $N$ cannot be submitted before Stage $N-1$ is completed or meets prerequisite rules.
3. **Case Initialization Endpoint:**
   - Implement `POST /api/company-verification/case` to create or retrieve the existing active case and populate default 6 stages in `verification_stages`.
4. **Stage Update Endpoints:**
   - Implement `PATCH /api/company-verification/case/{caseId}/stages/{stageKey}` to update draft data and calculate completion percentage.
5. **Automated Tests:**
   - Add unit and integration tests verifying transition rules, prerequisite checks, and concurrent state updates.
