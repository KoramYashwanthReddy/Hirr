# Module 1: Module Dependency Map
## HirrApp — Company Verification & Onboarding System

This document visualizes the dependencies, service interactions, and data flows between Module 1 and surrounding platform subsystems.

---

### 1. Architectural Dependency Graph

```
                                  +------------------------------------+
                                  |         SPRING SECURITY            |
                                  | (JWT, UserPrincipal, Roles)        |
                                  +------------------------------------+
                                                    ^
                                                    | (Auth & Identity)
                                                    v
+----------------------------------------------------------------------------------------------------------+
|                                    MODULE 1: VERIFICATION ARCHITECTURE                                   |
|                                                                                                          |
|   +-------------------------------------+                +---------------------------------------+       |
|   | CompanyAccessPolicyService (Engine) |<-------------->| CompanyVerificationController (REST)  |       |
|   | - Pre-approval feature gates        |                | - GET /architecture-overview          |       |
|   | - Multi-tenant IDOR checks          |                | - GET /stages/catalog                 |       |
|   | - Verification status evaluator     |                | - GET /access-policy/{id}             |       |
|   +-------------------------------------+                | - GET /access-policy/evaluate         |       |
|                      ^                                   +---------------------------------------+       |
+----------------------|-------------------------------------------------------^---------------------------+
                       |                                                       |
        (Enforces gate)|                                                       | (HTTP Calls)
                       v                                                       |
+------------------------------------+                         +----------------------------------+
|           RECRUITMENT              |                         |           FRONTEND               |
|      (CompanyJobServiceImpl)       |                         |  Company Owner / Verification    |
| - createJob() throws 400 if        |                         |  - verification.html             |
|   company not APPROVED             |                         |  - verification.css              |
+------------------------------------+                         |  - verification.js               |
                                                               |  - verification.api.js           |
                                                               +----------------------------------+
                       ^
                       |
+----------------------------------------------------------------------------------------------------------+
|                                       SUPPORTING PLATFORM SUBSYSTEMS                                     |
|                                                                                                          |
|   +--------------------------+  +--------------------------+  +--------------------------------------+   |
|   |    TENANT / COMPANY      |  |     DOCUMENT STORAGE     |  |          AUDIT & COMPLIANCE          |   |
|   | - Company                |  | - VerificationDocument   |  | - VerificationAuditEvent             |   |
|   | - CompanyMember          |  | - Virus Scanner (ClamAV) |  | - VerificationAuditRepository        |   |
|   | - CompanyMemberRepo      |  | - SHA-256 Validator      |  | - Immutable state event logs         |   |
|   +--------------------------+  +--------------------------+  +--------------------------------------+   |
|                                                                                                          |
|   +--------------------------+  +--------------------------+  +--------------------------------------+   |
|   |     WORKFLOW ENGINE      |  |    ADMIN VERIFICATION    |  |       NOTIFICATION SUBSYSTEM         |   |
|   | - CompanyWorkflowEngine  |  | - AdminVerificationServ. |  | - EmailService                       |   |
|   | - CompanyVerificationCase|  | - Reviewer assignments   |  | - Review status updates              |   |
|   | - VerificationStage      |  | - Anti-Self-Approval     |  | - Clarification alerts               |   |
|   +--------------------------+  +--------------------------+  +--------------------------------------+   |
+----------------------------------------------------------------------------------------------------------+
```

---

### 2. Upstream and Downstream Dependencies

| Subsystem | Direction | Dependency Nature |
| :--- | :--- | :--- |
| `com.hyrrapp.modules.auth` | Upstream | Supplies `UserPrincipal`, authenticated user ID, and JWT credentials. |
| `com.hyrrapp.modules.company.model` | Upstream | Provides core entities (`Company`, `CompanyMember`, `CompanyVerificationCase`). |
| `com.hyrrapp.modules.company.repository` | Upstream | Provides tenant data access and persistence. |
| `com.hyrrapp.modules.job` | Downstream | `CompanyJobServiceImpl` calls `CompanyAccessPolicyService.enforceRecruitmentAccess()` before inserting jobs into database. |
| `com.hyrrapp.modules.company.controller` | Boundary | Exposes REST APIs to frontend clients. |
| `static/app/company-owner/verification/` | Client | Consumes REST endpoints and renders interactive architecture telemetry. |
| `Module 2: State Machine & Stage Config` | Planned Consumer | Consumes the `VerificationStageCatalogDto` contract and `CompanyVerificationCase` lifecycle transitions. |
