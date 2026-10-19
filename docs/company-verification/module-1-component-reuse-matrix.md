# Module 1: Existing Component Reuse Matrix
## HirrApp — Company Verification & Onboarding System

This matrix classifies existing HirrApp capabilities into the 4 mandatory categories:
1. **EXISTS AND CAN BE REUSED (REUSE)**
2. **EXISTS BUT NEEDS EXTENSION (EXTEND)**
3. **DOES NOT EXIST AND MUST BE IMPLEMENTED (IMPLEMENT)**
4. **EXISTS BUT HAS A DEFECT THAT MUST BE DOCUMENTED OR FIXED (DEFECT_FIXED)**

---

### Component Classification Matrix

| Subsystem / Capability | Classification | Existing File(s) / Package | Notes & Actions Taken |
| :--- | :--- | :--- | :--- |
| **User & Authentication Framework** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.auth.*`, `JwtTokenProvider`, `SecurityConfig` | Reused for JWT token validation, `UserPrincipal` hydration, and role checking. |
| **Company Identity Entity** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.company.model.Company`, `CompanyRepository` | Reused authoritative tenant record (`verification_status`, `is_active`, `tier`). |
| **Company Membership Entity** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.company.model.CompanyMember`, `CompanyMemberRepository` | Reused for multi-tenant data isolation and authorization checks. |
| **Company Verification Case Entity** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.company.model.CompanyVerificationCase` | Reused lifecycle entity (`DRAFT`, `SUBMITTED`, `IN_REVIEW`, `APPROVED`, etc.). |
| **Verification Stage Entity** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.company.model.VerificationStage` | Reused entity tracking progressive verification steps. |
| **Verification Document Entity & Service**| `EXISTS AND CAN BE REUSED` | `VerificationDocument`, `VerificationDocumentService` | Reused for secure storage, MIME type validation, and SHA-256 integrity. |
| **Verification Review Entity** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.company.model.VerificationReview` | Reused for reviewer decision recording and feedback. |
| **Verification Audit Trail** | `EXISTS AND CAN BE REUSED` | `VerificationAuditEvent`, `VerificationAuditRepository` | Reused for recording immutable state transitions. |
| **Company Workflow Engine** | `EXISTS AND CAN BE REUSED` | `CompanyWorkflowEngineService` | Reused state machine transitions. |
| **Admin Review Service** | `EXISTS AND CAN BE REUSED` | `AdminVerificationService` | Reused for reviewer decision processing. |
| **Company Verification Controller** | `EXISTS BUT NEEDS EXTENSION` | `com.hyrrapp.modules.company.controller.CompanyVerificationController` | **EXTENDED** in Module 1 with architecture overview, stage catalog, and policy evaluation endpoints. |
| **Central Access Policy Service** | `DOES NOT EXIST AND MUST BE IMPLEMENTED` | `com.hyrrapp.modules.company.service.CompanyAccessPolicyService` (new) | **IMPLEMENTED** in Module 1 to evaluate feature flags, pre-approval blocks, and tenant access. |
| **Recruitment Feature Gating in Jobs Service** | `EXISTS BUT HAS A DEFECT THAT MUST BE FIXED` | `com.hyrrapp.modules.job.service.impl.CompanyJobServiceImpl` | **FIXED** in Module 1: injected `CompanyAccessPolicyService.enforceRecruitmentAccess(companyId)` to prevent unapproved companies from posting jobs. |
| **Verification Architecture Overview UI** | `DOES NOT EXIST AND MUST BE IMPLEMENTED` | `static/app/company-owner/verification/` (new) | **IMPLEMENTED** 4-file architecture overview adhering to strict four-file rule (`.html`, `.css`, `.js`, `.api.js`). |
| **Company Owner Sidebar Navigation** | `EXISTS BUT NEEDS EXTENSION` | `sidebar.html`, `sidebar.js` | **EXTENDED** in Module 1 to include the Verification Architecture navigation link under ORGANIZATION. |
| **Verification Stage Configuration Engine (Module 2)** | `DOES NOT EXIST - PLANNED FOR MODULE 2` | `com.hyrrapp.modules.company.statemachine.*` | Formally handed off to Module 2. Documented specifications and catalog contracts. |
| **Document Virus Scanner Integration** | `EXISTS AND CAN BE REUSED` | `DocumentSecurityValidator`, `ClamAvScannerService` | Reused for scanning evidence uploads. |
| **Email Notification Dispatcher** | `EXISTS AND CAN BE REUSED` | `com.hyrrapp.modules.notification.service.EmailService` | Reused for verification status update alerts. |

---

### Conclusion
By conducting this audit and reuse classification, Module 1 avoided creating duplicate tables or redundant services, remediated a critical security vulnerability in job posting permissions, established the central access control layer, and added the required functional architecture overview UI.
