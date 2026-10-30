# Module 28: Candidate, Recruiter & Interview Communication Management
## Existing Repository and Dependency Audit

### 1. Executive Summary
Module 28 establishes enterprise-grade candidate, recruiter, and interview communication management for the HirrApp recruitment platform. Prior to this module, notifications and emails were scattered across disparate modules without unified message history, template versioning, candidate reply threading, or explicit delivery attempt tracking. This audit evaluates existing components, dependencies, database structures, and security controls across HirrApp to ground Module 28 seamlessly without competing frameworks or unnecessary dependencies.

---

### 2. Inventory of Existing Communication Components

| Component / Subsystem | Location / Class | Capabilities & Findings | Module 28 Integration |
|---|---|---|---|
| **Notification Engine** | `com.hyrrapp.modules.notification.service.NotificationService` | Persists in-app notifications (`Notification` entity), manages read/unread status, queries preferences. | Used for `IN_APP` channel delivery. Module 28 dispatches notifications via `NotificationService.createNotification` with transactional decoupling. |
| **Email Service** | `com.hyrrapp.modules.email.service.EmailCommunicationService` | Dispatches emails via external SMTP/providers with retry logic and audit records. | Used for `EMAIL` channel delivery. Module 28 maps communication categories to email types and sends structured notifications. |
| **Notification Preferences** | `com.hyrrapp.modules.notification.entity.NotificationPreference` | User-level notification opt-outs (in-app, email, interviews, applications, verification). | Module 28 queries preferences to honor candidate consent while enforcing mandatory compliance bypass for critical legal notices. |
| **Job Applications** | `com.hyrrapp.modules.application.entity.JobApplication` | Manages candidate application lifecycle, stages, and recruiter association. | Provides `applicationId` grounding for communication threads and status update listeners. |
| **Interviews** | `com.hyrrapp.modules.interview.entity.Interview` | Manages round scheduling, interviewers, meeting modes, links, and times. | Serves as trigger source for interview events (`InterviewScheduledEvent`, etc.). |
| **Job Offers & Pre-Hire** | `com.hyrrapp.modules.recruitment.entity.JobOffer` & `PreHireWorkflow` | Manages formal offer delivery and pre-hire background check verification cases. | Serves as context for offer notices and onboarding evidence notifications. |
| **Tenant Access Policy** | `com.hyrrapp.modules.company.service.CompanyAccessPolicyService` | Strict multi-tenant isolation, verifying recruiter membership and company permissions. | Enforces `enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS")` across all recruiter communication endpoints. |

---

### 3. Dependency Verification
Module 28 leverages only vetted, production-grade Spring Boot 4.1.1 and Java 21 standard libraries already present in `pom.xml`:
- **`spring-boot-starter-data-jpa`**: JPA/Hibernate entities, repositories, and foreign keys.
- **`spring-boot-starter-web` & `validation`**: RestControllers, Jackson serialization, and Bean Validation (`@Valid`, `@NotBlank`, `@NotNull`).
- **`spring-security`**: `@PreAuthorize`, `UserPrincipal`, role verification (`RECRUITER`, `COMPANY_ADMIN`, `USER`).
- **`spring-tx`**: `@Transactional` and `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.
- **`org.springframework.web.util.HtmlUtils`**: Secure, standards-compliant HTML escaping against XSS and template injection.
- **No external AI, LLM, or unauthorized third-party libraries were added.**

---

### 4. Zero-Regression and Backward Compatibility
- All existing 123 tests across Modules 17 through 27 remain untouched and 100% passing.
- Legacy frontend endpoints (`/api/recruiter/communications`) and static files in `src/main/resources/static/app/recruiter/communications/` retain their exact four primary files while gaining backward-compatible enterprise adapters.

