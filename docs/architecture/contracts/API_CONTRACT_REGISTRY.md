# HirrApp REST API Contract Registry
## Authoritative Inventory of Existing Endpoints and Proposed Service-to-Service REST Contracts

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-API  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Registry Architecture & Standards

All REST API contracts in this registry adhere to the following architectural standards:
1. **Public Client Endpoints (`/api/*` or `/api/v1/*`):** Route through `hyrrapp-gateway`, authenticate via Bearer JWT, and accept/return standard `ApiResponse<T>`.
2. **Internal Service Endpoints (`/internal/v1/*`):** Direct service-to-service synchronous calls via OpenFeign, protected by internal gateway secrets (`X-Internal-Service-Key`) and mTLS, bypassing public ingress.
3. **Identifier Integrity:** All cross-domain request and response references use scalar IDs (`userId`, `companyId`, `jobId`, `applicationId`), never exposing internal JPA entity graphs.
4. **Error Transparency:** All endpoints map domain exceptions to `com.hyrrapp.common.api.ErrorResponse` with standard `ErrorCode` constants.

---

## 2. Existing Monolith REST API Inventory (Verified Code Evidence)

This section documents verified endpoints currently active in the monolith's controllers.

### 2.1 Identity Domain (`hyrrapp-identity-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-IAM-001` | `POST /api/auth/register` | `IMPLEMENTED` | Identity | `RegisterRequest` | `ApiResponse<AuthResponse>` | Public | `com.hyrrapp.modules.auth.controller.AuthController` | Web Client, Mobile |
| `API-IAM-002` | `POST /api/auth/login` | `IMPLEMENTED` | Identity | `LoginRequest` | `ApiResponse<AuthResponse>` | Public | `AuthController.java` | Web Client, Mobile |
| `API-IAM-003` | `POST /api/auth/refresh` | `IMPLEMENTED` | Identity | `RefreshTokenRequest` | `ApiResponse<TokenRefreshResponse>` | Public | `AuthController.java` | Web Client |
| `API-IAM-004` | `POST /api/auth/logout` | `IMPLEMENTED` | Identity | Header `Authorization` | `ApiResponse<Void>` | Authenticated | `AuthController.java` | Web Client |
| `API-IAM-005` | `POST /api/auth/2fa/setup` | `IMPLEMENTED` | Identity | None | `ApiResponse<TwoFactorSetupResponse>` | Authenticated | `TwoFactorController.java` | Web Client |
| `API-IAM-006` | `POST /api/auth/2fa/verify` | `IMPLEMENTED` | Identity | `TwoFactorVerifyRequest` | `ApiResponse<AuthResponse>` | Public (Session Token) | `TwoFactorController.java` | Web Client |
| `API-IAM-007` | `GET /api/users/me` | `IMPLEMENTED` | Identity | None | `ApiResponse<UserDto>` | Authenticated (Any) | `UserController.java` | Web Client, Gateway |

---

### 2.2 Profile Domain (`hyrrapp-profile-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-PRF-001` | `GET /api/profile` | `IMPLEMENTED` | Profile | None | `ApiResponse<UserProfileResponse>` | Authenticated | `ProfileController.java` | Web Client |
| `API-PRF-002` | `PUT /api/profile` | `IMPLEMENTED` | Profile | `UserProfileUpdateRequest` | `ApiResponse<UserProfileResponse>` | Authenticated | `ProfileController.java` | Web Client |
| `API-PRF-003` | `POST /api/profile/skills` | `IMPLEMENTED` | Profile | `UserSkillCreateRequest` | `ApiResponse<UserSkillDto>` | Authenticated | `ProfileController.java` | Web Client |
| `API-PRF-004` | `POST /api/profile/documents/resume` | `IMPLEMENTED` | Profile | `MultipartFile file` | `ApiResponse<UserDocumentDto>` | Authenticated | `ProfileController.java` | Web Client |
| `API-PRF-005` | `GET /api/profile/privacy` | `IMPLEMENTED` | Profile | None | `ApiResponse<ProfilePrivacyDto>` | Authenticated | `ProfilePrivacyController.java` | Web Client |

---

### 2.3 Company Domain (`hyrrapp-company-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-CMP-001` | `POST /api/company/register` | `IMPLEMENTED` | Company | `CompanyRegistrationRequest` | `ApiResponse<CompanyDto>` | Authenticated | `CompanyRegistrationController.java` | Web Client |
| `API-CMP-002` | `GET /api/company/{id}` | `IMPLEMENTED` | Company | None | `ApiResponse<CompanyDto>` | Public / Auth | `CompanyViewController.java` | Web Client |
| `API-CMP-003` | `POST /api/company/{id}/members/invite` | `IMPLEMENTED` | Company | `CompanyMemberInviteRequest` | `ApiResponse<CompanyMemberDto>` | `COMPANY_ADMIN`, `COMPANY_OWNER` | `CompanyManagementController.java` | Web Client |
| `API-CMP-004` | `POST /api/company-verification/submit` | `IMPLEMENTED` | Company | `CompanyVerificationSubmitRequest` | `ApiResponse<VerificationCaseDto>` | `COMPANY_OWNER` | `CompanyVerificationController.java` | Web Client |
| `API-CMP-005` | `GET /api/company/{id}/workspaces` | `IMPLEMENTED` | Company | None | `ApiResponse<List<WorkspaceDto>>` | Company Members | `CompanyTenantController.java` | Web Client |

---

### 2.4 Job Domain (`hyrrapp-job-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-JOB-001` | `GET /api/jobs` | `IMPLEMENTED` | Job | Params: `page, size, query` | `ApiResponse<PageResponse<JobPostingDto>>` | Public | `UserJobController.java` | Web Client |
| `API-JOB-002` | `GET /api/jobs/{id}` | `IMPLEMENTED` | Job | None | `ApiResponse<JobPostingDetailsDto>` | Public | `UserJobController.java` | Web Client |
| `API-JOB-003` | `POST /api/recruiter/jobs` | `IMPLEMENTED` | Job | `JobPostingCreateRequest` | `ApiResponse<JobPostingDto>` | `RECRUITER`, `COMPANY_ADMIN` | `RecruiterController.java` | Recruiter Portal |
| `API-JOB-004` | `PUT /api/recruiter/jobs/{id}` | `IMPLEMENTED` | Job | `JobPostingUpdateRequest` | `ApiResponse<JobPostingDto>` | `RECRUITER`, `COMPANY_ADMIN` | `RecruiterController.java` | Recruiter Portal |
| `API-JOB-005` | `GET /api/jobs/{jobId}/application-form` | `IMPLEMENTED` | Job | None | `ApiResponse<JobFormVersionDto>` | Public / Auth | `CandidateJobFormController.java` | Candidate Apply Flow |
| `API-JOB-006` | `PUT /api/company/{companyId}/forms/{formId}/draft` | `IMPLEMENTED` | Job | `List<JobFormFieldDto>` | `ApiResponse<JobFormDto>` | `RECRUITER`, `COMPANY_ADMIN` | `DynamicJobFormController.java` | Recruiter Form Editor |
| `API-JOB-007` | `POST /api/company/{companyId}/forms/{formId}/publish` | `IMPLEMENTED` | Job | None | `ApiResponse<JobFormVersionDto>` | `RECRUITER`, `COMPANY_ADMIN` | `DynamicJobFormController.java` | Recruiter Form Editor |

---

### 2.5 Application Domain (`hyrrapp-application-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-APP-001` | `POST /api/jobs/{id}/apply` | `IMPLEMENTED` | Application | `JobApplicationSubmissionRequest` | `ApiResponse<JobApplicationResponse>` | Authenticated (`ROLE_USER` / Candidate) | `UserJobController.java:47-60` | Candidate Apply UI |
| `API-APP-002` | `GET /api/applications/me` | `IMPLEMENTED` | Application | Params: `page, size` | `ApiResponse<PageResponse<JobApplicationResponse>>` | Authenticated Candidate | `JobApplicationController.java` | Candidate Portal |
| `API-APP-003` | `GET /api/recruiter/applications` | `IMPLEMENTED` | Application | Params: `jobId, stage, page, size` | `ApiResponse<PageResponse<JobApplicationResponse>>` | `RECRUITER`, `COMPANY_ADMIN` | `RecruiterJobApplicationController.java` | Recruiter Pipeline |
| `API-APP-004` | `PUT /api/recruiter/applications/{id}/status` | `IMPLEMENTED` | Application | `ApplicationStatusUpdateRequest` | `ApiResponse<JobApplicationResponse>` | `RECRUITER`, `COMPANY_ADMIN` | `RecruiterJobApplicationController.java` | Recruiter Pipeline |
| `API-APP-005` | `POST /api/applications/{id}/withdraw` | `IMPLEMENTED` | Application | None | `ApiResponse<Void>` | Application Owner | `JobApplicationController.java` | Candidate Portal |

---

### 2.6 Interview Domain (`hyrrapp-interview-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-INT-001` | `POST /api/interviews/schedule` | `IMPLEMENTED` | Interview | `InterviewScheduleRequest` | `ApiResponse<InterviewDto>` | `RECRUITER`, `HIRING_MANAGER` | `InterviewController.java` | Recruiter UI |
| `API-INT-002` | `GET /api/interviews/{id}` | `IMPLEMENTED` | Interview | None | `ApiResponse<InterviewDto>` | Participant / Recruiter | `InterviewController.java` | Calendar UI |
| `API-INT-003` | `POST /api/interviews/{id}/feedback` | `IMPLEMENTED` | Interview | `InterviewFeedbackRequest` | `ApiResponse<InterviewFeedbackDto>` | Assigned Interviewer | `InterviewController.java` | Interviewer Portal |
| `API-INT-004` | `POST /api/interviews/{id}/reschedule` | `IMPLEMENTED` | Interview | `InterviewRescheduleRequest` | `ApiResponse<InterviewDto>` | Recruiter / Candidate | `InterviewController.java` | Calendar UI |

---

### 2.7 Billing Domain (`hyrrapp-billing-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-BIL-001` | `GET /api/billing/plans` | `IMPLEMENTED` | Billing | None | `ApiResponse<List<SubscriptionPlanDto>>` | Public | `PlanCatalogController.java` | Pricing Page |
| `API-BIL-002` | `GET /api/billing/subscription/current` | `IMPLEMENTED` | Billing | None | `ApiResponse<CompanySubscriptionDto>` | `COMPANY_ADMIN`, `COMPANY_OWNER` | `CanonicalSubscriptionController.java` | Company Billing Settings |
| `API-BIL-003` | `POST /api/billing/checkout` | `IMPLEMENTED` | Billing | `CustomerCheckoutRequest` | `ApiResponse<CheckoutResponseDto>` | `COMPANY_OWNER` | `CustomerCheckoutController.java` | Checkout Flow |
| `API-BIL-004` | `GET /api/billing/quotas/current` | `IMPLEMENTED` | Billing | None | `ApiResponse<QuotaSummaryDto>` | Company Members | `CustomerQuotaController.java` | Recruiter Dashboard |
| `API-BIL-005` | `POST /api/billing/webhook/stripe` | `IMPLEMENTED` | Billing | Raw Webhook Payload | `ApiResponse<Void>` | Stripe Signature Header | `PaymentWebhookController.java` | Stripe Engine |

---

### 2.8 Notification Domain (`hyrrapp-notification-service`)

| Contract ID | Route & Method | Status | Owner | Request DTO | Response DTO | Auth & RBAC | Code Evidence | Consumers |
|---|---|---|---|---|---|---|---|---|
| `API-NTF-001` | `GET /api/notifications` | `IMPLEMENTED` | Notification | Params: `unreadOnly, page, size` | `ApiResponse<PageResponse<NotificationDto>>` | Authenticated | `NotificationController.java` | In-App Bell UI |
| `API-NTF-002` | `PUT /api/notifications/{id}/read` | `IMPLEMENTED` | Notification | None | `ApiResponse<Void>` | Notification Recipient | `NotificationController.java` | In-App Bell UI |
| `API-NTF-003` | `PUT /api/notifications/preferences` | `IMPLEMENTED` | Notification | `NotificationPreferencesRequest` | `ApiResponse<NotificationPreferencesDto>` | Authenticated | `NotificationPreferenceController.java` | User Settings |

---

## 3. Proposed Inter-Service REST API Contracts (`/internal/v1/*`)

These synchronous endpoints are required for target service boundaries. They are NOT exposed to the public internet and communicate exclusively over private VPC networks using OpenFeign clients.

| Contract ID | Route & Method | Status | Owner (Provider) | Target Consumer | Purpose | Request DTO | Response DTO | Timeout & Fallback |
|---|---|---|---|---|---|---|---|---|
| `API-INTL-JOB-001` | `GET /internal/v1/jobs/{jobId}/form-schema` | `PROPOSED` | `hyrrapp-job-service` | `hyrrapp-application-service` | Retrieve active published dynamic form schema for validation | None | `JobFormVersionDto` | 800ms. Fallback to Redis schema cache (TTL=24h) |
| `API-INTL-JOB-002` | `POST /internal/v1/jobs/{jobId}/form-schema/validate` | `PROPOSED` | `hyrrapp-job-service` | `hyrrapp-application-service` | Authoritatively validate candidate answers against schema | `JobFormSubmissionValidationRequest` | `JobFormValidationResultDto` | 1000ms. If timeout, reject with HTTP 503 retryable |
| `API-INTL-CMP-001` | `GET /internal/v1/companies/{companyId}/status` | `PROPOSED` | `hyrrapp-company-service` | `hyrrapp-job-service`, `hyrrapp-billing-service` | Verify company is active, verified, and not suspended | None | `CompanyStatusDto` | 500ms. Fallback to Redis cache (TTL=60s) |
| `API-INTL-BIL-001` | `POST /internal/v1/billing/quotas/jobs/check-and-reserve` | `PROPOSED` | `hyrrapp-billing-service` | `hyrrapp-job-service` | Verify company has available job slots before publishing | `QuotaReservationRequest` | `QuotaReservationResultDto` | 1000ms. Fallback: Save job as `DRAFT`, block `PUBLISHED` |
| `API-INTL-APP-001` | `GET /internal/v1/applications/{id}/summary` | `PROPOSED` | `hyrrapp-application-service` | `hyrrapp-interview-service` | Retrieve candidate summary & status for interview scheduling | None | `ApplicationSummaryDto` | 500ms. Fail fast if application does not exist |
| `API-INTL-IAM-001` | `GET /internal/v1/users/{userId}/status` | `PROPOSED` | `hyrrapp-identity-service` | `hyrrapp-company-service` | Verify user exists and is active when inviting member | None | `UserAccountStatusDto` | 500ms. Fail fast if user does not exist |
