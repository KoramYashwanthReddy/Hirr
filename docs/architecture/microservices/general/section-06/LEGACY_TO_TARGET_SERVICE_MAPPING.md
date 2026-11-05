# Legacy to Target Service Mapping Matrix
## Traceable Mapping from Existing Monolith Packages to the 13 Autonomous Domain Microservices

**Platform:** HirrApp Enterprise Talent Platform  
**Target Architecture:** Tier-1 MNC Microservices (Database-per-Service, Event-Driven, Ingress Gateway)  
**Document Code:** MIGRATION-DELIVERABLE-02  
**Status:** Baseline Final  

---

## 1. Target Domain Microservices Overview

The target microservices architecture partitions HirrApp into **13 independent, single-writer domain services** fronted by an edge API gateway:

```
[ Edge API Gateway (hyrrapp-gateway) ]
  ├── 1. hyrrapp-identity-service     (IAM, Authentication, MFA, Roles)
  ├── 2. hyrrapp-profile-service      (Candidate/Member Profiles, Resumes, Preferences)
  ├── 3. hyrrapp-company-service      (Companies, Workspaces, Verification, Members)
  ├── 4. hyrrapp-job-service          (Job Lifecycle, Categories, Dynamic Form Templates)
  ├── 5. hyrrapp-application-service  (Candidate Applications, Pipeline, Answers Ledger)
  ├── 6. hyrrapp-interview-service    (Interviews, Schedules, Availability, Scorecards)
  ├── 7. hyrrapp-social-service       (Follow Graph, InMail Messaging, WebSocket Chat, Feeds)
  ├── 8. hyrrapp-recommendation-svc   (AI Matching Engine, Ranking, Impression Analytics)
  ├── 9. hyrrapp-billing-service      (Subscriptions, Pricing Plans, Invoices, Webhooks)
  ├── 10. hyrrapp-notification-svc    (Multi-channel Email, In-app Alerts, Webhooks)
  ├── 11. hyrrapp-governance-service  (Super Admin, Audit Hash Chain, Moderation, Feature Flags)
  ├── 12. hyrrapp-search-service      (Elasticsearch Faceted Query Engine, Projections)
  └── 13. hyrrapp-common (Shared Library: Zero-persistence DTOs, Security Headers, Tracing)
```

---

## 2. Exhaustive Service-by-Service Mapping

### Service 1: `hyrrapp-identity-service` (Port 8081)
- **Target Responsibility:** Single-writer authority for user accounts, credentials, password resets, multi-factor secrets, refresh tokens, role assignments, and external federated identities (Google, LinkedIn).
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/auth/`
  - `src/main/java/com/hyrrapp/modules/identity/`
- **Key Entities Migrated:**
  - `com.hyrrapp.modules.auth.entity.User`
  - `com.hyrrapp.modules.auth.entity.Role`
  - `com.hyrrapp.modules.auth.entity.RefreshToken`
  - `com.hyrrapp.modules.auth.entity.TwoFactorSecret`
  - `com.hyrrapp.modules.identity.entity.ExternalIdentity`
- **Primary Controllers & Endpoints:**
  - `AuthController`: `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout`
  - `TwoFactorController`: `/api/auth/2fa/setup`, `/api/auth/2fa/verify`
- **Frontend Dependencies:** `src/main/resources/static/auth/` (login.html, register.html, 2fa.html, reset-password.html).
- **Cross-Domain Couplings to Sever:**
  - Sever direct JPA relationship from `User` to `UserProfile` and `CompanyMember`.
  - On user registration, emit `MemberRegisteredEvent(userId, email, role, timestamp)` to Kafka topic `identity.member.v1`.
- **Extraction Order:** Phase 3 (Immediate Priority).

---

### Service 2: `hyrrapp-profile-service` (Port 8084)
- **Target Responsibility:** Single-writer authority for professional candidate profiles, career histories, education, skills, resume documents, and job seeker preferences.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/user/`
  - `src/main/java/com/hyrrapp/modules/candidate/`
  - `src/main/java/com/hyrrapp/modules/preference/`
- **Key Entities Migrated:**
  - `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserDocument`
  - `CandidateResume`, `ResumeParsingSession`
  - `UserPreference`, `UserJobPreference`
- **Primary Controllers & Endpoints:**
  - `ProfileController`: `/api/profile/me`, `/api/v1/profile/**`
  - `CandidateResumeController`: `/api/candidate/resumes/**`
  - `JobPreferenceController`: `/api/v1/user/preferences/**`
- **Frontend Dependencies:** `src/main/resources/static/app/user/profile/`, `resume-builder/`, `user-profile/`.
- **Cross-Domain Couplings to Sever:**
  - Convert `@OneToOne User user` in `UserProfile` to scalar `Long userId`.
  - Listen to `identity.member.v1` event to create initial profile stub.
  - Publish `ProfileUpdatedEvent` to Kafka topic `profile.updated.v1`.
- **Extraction Order:** Phase 3.

---

### Service 3: `hyrrapp-company-service` (Port 8088)
- **Target Responsibility:** Single-writer authority for company organizations, tenant workspaces, company member role assignments, legal business verification cases, and hiring manager workspace structures.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/company/`
  - `src/main/java/com/hyrrapp/modules/hiringmanager/`
- **Key Entities Migrated:**
  - `Company`, `CompanyMember`, `CompanyRolePermission`, `CompanyVerificationCase`
  - `HiringManagerWorkspace`, `TeamRequisition`
- **Primary Controllers & Endpoints:**
  - `CompanyController`: `/api/company/**`
  - `CompanyVerificationController`: `/api/company-verification/**`
  - `HiringManagerController`: `/api/hiring-manager/**`
- **Frontend Dependencies:** `src/main/resources/static/app/company-owner/`, `company-admin/`, `hiring-manager/`.
- **Cross-Domain Couplings to Sever:**
  - In `CompanyMember`, replace `@ManyToOne User user` with scalar `Long userId`.
  - Publish `CompanyVerifiedEvent` to Kafka topic `company.lifecycle.v1`.
- **Extraction Order:** Phase 4.

---

### Service 4: `hyrrapp-job-service` (Port 8085)
- **Target Responsibility:** Single-writer authority for job postings, recruitment requirements, salary ranges, categories, and the Dynamic Job Form Engine (templates, versions, conditional rules).
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/jobs/`
  - `src/main/java/com/hyrrapp/modules/jobs/form/`
- **Key Entities Migrated:**
  - `JobPosting`, `JobCategory`
  - `JobForm`, `JobFormVersion`
- **Primary Controllers & Endpoints:**
  - `JobPostingController`: `/api/jobs/**`, `/api/v1/jobs/**`
  - `JobFormController`: `/api/v1/jobs/{jobId}/forms/**`
- **Frontend Dependencies:** `src/main/resources/static/app/recruiter/jobs/`, `app/user/jobs/`, `app/user/job-detail/`.
- **Cross-Domain Couplings to Sever:**
  - Sever `@ManyToOne Company company` in `JobPosting` -> replace with scalar `Long companyId`.
  - Sever `@ManyToOne User recruiter` in `JobPosting` -> replace with scalar `Long recruiterUserId`.
  - Publish `JobPostingPublishedEvent` to Kafka topic `jobs.lifecycle.v1`.
- **Extraction Order:** Phase 4.

---

### Service 5: `hyrrapp-application-service` (Port 8086)
- **Target Responsibility:** Single-writer authority for candidate job applications, pipeline stages, status transition history, recruiter notes, and the immutable job application submission ledger.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/application/`
  - `src/main/java/com/hyrrapp/modules/recruiter/`
- **Key Entities Migrated:**
  - `JobApplication`, `ApplicationStatusHistory`, `JobApplicationSubmissionLedger`
  - `RecruiterPipelineStage`, `RecruiterNote`
- **Primary Controllers & Endpoints:**
  - `JobApplicationController`: `/api/applications/**`, `/api/v1/applications/**`
  - `RecruiterController`: `/api/recruiter/pipeline/**`
- **Frontend Dependencies:** `src/main/resources/static/app/user/applications/`, `app/recruiter/workflows/`.
- **Cross-Domain Couplings to Sever:**
  - Sever `@ManyToOne JobPosting job` and `@ManyToOne User candidate` in `JobApplication`.
  - Store scalar `Long jobId` and `Long candidateId`.
  - Validate form answers via internal REST call to `hyrrapp-job-service`.
  - On application submission, publish `ApplicationSubmittedEvent` to Kafka topic `application.pipeline.v1`.
- **Extraction Order:** Phase 4.

---

### Service 6: `hyrrapp-interview-service` (Port 8089)
- **Target Responsibility:** Single-writer authority for interview appointments, interviewer scheduling, calendar availability synchronization (Google, Outlook), evaluation rubrics, and structured scorecards.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/interview/`
  - `src/main/java/com/hyrrapp/modules/calendar/`
  - `src/main/java/com/hyrrapp/modules/interviewer/`
- **Key Entities Migrated:**
  - `Interview`, `InterviewParticipant`, `InterviewFeedback`
  - `CalendarConnection`, `AvailabilitySlot`
  - `InterviewerScorecard`, `EvaluationRubric`
- **Primary Controllers & Endpoints:**
  - `InterviewController`: `/api/interviews/**`
  - `CalendarController`: `/api/calendar/**`
  - `InterviewerScorecardController`: `/api/interviewer/scorecards/**`
- **Frontend Dependencies:** `src/main/resources/static/app/interviewer/`, `app/user/interviews/`, `calendar/`.
- **Cross-Domain Couplings to Sever:**
  - Store scalar `applicationId`, `candidateId`, and `interviewerUserId`.
  - Publish `InterviewScheduledEvent` to Kafka topic `interview.events.v1`.
- **Extraction Order:** Phase 5.

---

### Service 7: `hyrrapp-social-service` (Port 8090)
- **Target Responsibility:** Single-writer authority for member/company follow relationships, direct InMail messaging, real-time WebSocket chat threads, and social activity feeds.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/follow/`
  - `src/main/java/com/hyrrapp/modules/communications/`
  - `src/main/java/com/hyrrapp/modules/websocket/`
  - `src/main/java/com/hyrrapp/modules/dashboard/`
- **Key Entities Migrated:**
  - `CompanyFollow`, `MemberConnection`
  - `CommunicationMessage`, `DirectChatThread`
  - `MemberFeedPost`, `Announcement`
- **Primary Controllers & Endpoints:**
  - `CompanyFollowController`: `/api/v1/network/relationships/**`
  - `DirectMessageController`: `/api/v1/communications/**`
  - `DashboardFeedController`: `/api/v1/dashboard/feed/**`
  - `ChatWebSocketHandler`: `/ws/chat`
- **Frontend Dependencies:** `src/main/resources/static/app/user/network/`, `messaging/`, `dashboard/`.
- **Cross-Domain Couplings to Sever:**
  - Uses scalar `followerUserId` and `targetCompanyId`/`targetUserId`.
- **Extraction Order:** Phase 5.

---

### Service 8: `hyrrapp-recommendation-service` (Port 8087)
- **Target Responsibility:** Single-writer authority for candidate-to-job matching vectors, match scoring engine, career intelligence, user learning objectives, and impression tracking.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/recommendation/`
- **Key Entities Migrated:**
  - `CandidateJobMatch`, `RecommendationActivity`, `UserLearningObjective`, `UserSavedJob`
- **Primary Controllers & Endpoints:**
  - `RecommendationFeedController`: `/api/v1/recommendations/feed`
  - `RecommendationTrackingController`: `/api/v1/recommendations/impressions`
  - `SkillGapRecommendationController`: `/api/v1/recommendations/skill-gaps`
- **Frontend Dependencies:** `src/main/resources/static/app/user/career-growth/`, `recommendations.js`.
- **Cross-Domain Couplings to Sever:**
  - Consumes `JobPostingPublishedEvent` and `ProfileUpdatedEvent` from Kafka to calculate match vectors in the background. Zero synchronous coupling to jobs or profile databases.
- **Extraction Order:** Phase 5.

---

### Service 9: `hyrrapp-billing-service` (Port 8083) - *ALREADY EXTRACTED*
- **Target Responsibility:** Single-writer authority for commercial subscription plans (Free ₹1, Premium ₹5, Pro ₹15), company/user active subscriptions, invoices, payment records, Razorpay webhook reconciliation, and feature entitlement quotas.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/billing/`
- **Current Service Location:** `services/hyrrapp-billing-service/`
- **Key Entities Migrated:**
  - `SubscriptionPlanEntity`, `PlanVersionEntity`, `SubscriptionEntity`, `InvoiceEntity`, `TransactionRecord`
- **Primary Controllers & Endpoints:**
  - `SubscriptionController`: `/api/billing/**`, `/api/v1/billing/**`
  - `CheckoutController`: `/api/subscription/checkout`
  - `RazorpayWebhookController`: `/api/billing/webhook`
- **Frontend Dependencies:** `src/main/resources/static/app/user/billing/`, `subscription/`, `upgrade/`.
- **Hardening Required:** Enforce mandatory webhook signature verification; resolve company ID from signed gateway context header rather than caller payload.
- **Extraction Order:** Complete (Hardening in Phase 1).

---

### Service 10: `hyrrapp-notification-service` (Port 8082) - *ALREADY EXTRACTED*
- **Target Responsibility:** Single-writer authority for notification inboxes, multi-channel alert delivery (Email SMTP, SendGrid, Twilio SMS), alert preferences, and webhook retries.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/notification/`
  - `src/main/java/com/hyrrapp/modules/email/`
  - `src/main/java/com/hyrrapp/modules/webhook/`
- **Current Service Location:** `services/hyrrapp-notification-service/`
- **Key Entities Migrated:**
  - `NotificationRecord`, `NotificationPreference`
  - `EmailDeliveryRecord`, `EmailTemplate`
  - `InboundWebhookEvent`, `WebhookDeliveryLog`
- **Primary Controllers & Endpoints:**
  - `NotificationController`: `/api/notifications/**`, `/api/v1/notifications/**`
  - `WebhookEndpointController`: `/api/v1/webhooks/**`
- **Frontend Dependencies:** `src/main/resources/static/app/user/notifications/`, `webhooks/`.
- **Hardening Required:** Enforce caller identity verification on `/api/notifications/user` using signed `X-Auth-User-Id` header.
- **Extraction Order:** Complete (Hardening in Phase 1).

---

### Service 11: `hyrrapp-governance-service` (Port 8091)
- **Target Responsibility:** Single-writer authority for SHA-256 hash-chained immutable audit logs, platform moderation cases, dynamic feature flag toggles, scheduled automation rules, and third-party enterprise ATS connectors.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/superadmin/`
  - `src/main/java/com/hyrrapp/modules/automation/`
  - `src/main/java/com/hyrrapp/modules/featureflag/`
  - `src/main/java/com/hyrrapp/modules/integration/`
- **Key Entities Migrated:**
  - `SuperAdminAuditLog`, `ModerationReport`, `ModerationSettings`
  - `AutomationRule`, `AutomationExecution`
  - `FeatureFlag`, `FlagEnvironmentConfig`
  - `IntegrationInstance`, `IntegrationLog`
- **Primary Controllers & Endpoints:**
  - `CanonicalAuditController`: `/api/super-admin/audit/**`
  - `SuperAdminModerationController`: `/api/super-admin/moderation/**`
  - `FeatureFlagController`: `/api/v1/flags/**`
  - `ApiIntegrationsController`: `/api/v1/integrations/**`
- **Frontend Dependencies:** `src/main/resources/static/app/superadmin/`, `admin/`, `integrations/`.
- **Extraction Order:** Phase 5.

---

### Service 12: `hyrrapp-search-service` (Port 8092)
- **Target Responsibility:** Search query execution, faceted indexing projections, saved searches, and recruitment analytics funnels.
- **Source Monolith Packages:**
  - `src/main/java/com/hyrrapp/modules/search/`
  - `src/main/java/com/hyrrapp/modules/analytics/`
- **Key Entities Migrated:**
  - `UserSearchHistory`, `SavedSearchQuery`
  - `FeatureAnalyticsEvent`, `UsageMetricSnapshot`
- **Primary Controllers & Endpoints:**
  - `JobSearchController`: `/api/v1/search/jobs`
  - `CandidateSearchController`: `/api/v1/search/candidates`
  - `AnalyticsController`: `/api/v1/analytics/**`
- **Frontend Dependencies:** `src/main/resources/static/app/user/search/`.
- **Storage:** Elasticsearch 8 cluster backed by Kafka indexing consumer.
- **Extraction Order:** Phase 5.

---

### Service 13: `hyrrapp-common` (Zero-Persistence Library)
- **Location:** `services/hyrrapp-common/`
- **Scope:** Shared API responses (`ApiResponse<T>`, `PageResponse<T>`), security utilities (`SignedHeaderExtractor`, `AuthContext`), W3C trace context interceptors, and event envelope models. **Zero JPA entities and zero SQL persistence**.
- **Status:** Verified and building cleanly.
