# Cross-Domain Repository Access Matrix

## Static Code Audit of Direct Persistence Cross-Injection

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 15 of 50 — Cross-Domain JPA Coupling Inventory  
**Status:** Baseline Final  

---

## 1. Inventory Summary

Scanned 301 repository interfaces across 30 monolith packages and discovered **483 cross-domain repository injections**, including **61 direct cross-domain write invocations** (potential single-writer violations).

### Access Distribution by Calling Domain

| Calling Domain | Cross-Domain Injections | Mutating Writes |
|---|---:|---:|
| `Recommendation (hyrrapp-recommendation-service)` | 115 | 3 |
| `Company (hyrrapp-company-service)` | 87 | 21 |
| `Governance (hyrrapp-governance-service)` | 52 | 6 |
| `Interview (hyrrapp-interview-service)` | 52 | 6 |
| `Billing (hyrrapp-billing-service)` | 41 | 2 |
| `Search/Analytics (hyrrapp-search-service)` | 33 | 1 |
| `Profile (hyrrapp-profile-service)` | 31 | 7 |
| `Social (hyrrapp-social-service)` | 24 | 1 |
| `Application (hyrrapp-application-service)` | 23 | 5 |
| `Other (common)` | 10 | 6 |
| `Notification (hyrrapp-notification-service)` | 7 | 2 |
| `IAM (hyrrapp-identity-service)` | 3 | 0 |
| `Other (eventbus)` | 3 | 0 |
| `Other (config)` | 1 | 1 |
| `Jobs (hyrrapp-job-service)` | 1 | 0 |

---

## 2. Single-Writer Violations & Mutating Injections

| Access ID | Calling Class | Calling Domain | Target Repository | Target Entity | Target Domain | Access Type | Extraction Blocker |
|---|---|---|---|---|---|---|---|
| **RACC-001** | `DefaultEventIdempotencyGuard` | Other (common) | `ConsumerInboxRepository` | `ConsumerInboxEntity` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-002** | `CompanyOnboardingSagaDefinition` | Other (common) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-003** | `CompanyOnboardingSagaDefinition` | Other (common) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-004** | `CompanyOnboardingSagaDefinition` | Other (common) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-005** | `CompanyOnboardingSagaDefinition` | Other (common) | `CompanyVerificationCaseRepository` | `CompanyVerificationCase` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-006** | `CompanyOnboardingSagaDefinition` | Other (common) | `CompanyOnboardingRepository` | `CompanyOnboarding` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-011** | `SuperAdminInitializer` | Other (config) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-029** | `JobApplicationServiceImpl` | Application (hyrrapp-application-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-038** | `CalendarFollowUpActionHandler` | Governance (hyrrapp-governance-service) | `CalendarEventRepository` | `CalendarEvent` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-042** | `RecruitmentFollowUpTaskActionHandler` | Governance (hyrrapp-governance-service) | `InterviewRepository` | `Interview` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-043** | `PlanCapabilityServiceImpl` | Billing (hyrrapp-billing-service) | `FeatureFlagRepository` | `FeatureFlag` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-053** | `OrganizationBillingServiceImpl` | Billing (hyrrapp-billing-service) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-096** | `CalendarAutomationServiceImpl` | Interview (hyrrapp-interview-service) | `AutomationRuleRepository` | `AutomationRule` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-097** | `CalendarAutomationServiceImpl` | Interview (hyrrapp-interview-service) | `AutomationExecutionRepository` | `AutomationExecution` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-100** | `CalendarAvailabilityServiceImpl` | Interview (hyrrapp-interview-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-110** | `CalendarNotificationServiceImpl` | Interview (hyrrapp-interview-service) | `NotificationPreferenceRepository` | `NotificationPreference` | Notification (hyrrapp-notification-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-127** | `CalendarTimezoneServiceImpl` | Interview (hyrrapp-interview-service) | `UserPreferenceRepository` | `UserPreference` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-128** | `CalendarTimezoneServiceImpl` | Interview (hyrrapp-interview-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-156** | `CompanyApprovalService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-159** | `CompanyInvitationService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-160** | `CompanyInvitationService` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-162** | `CompanyOwnershipTransferService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-164** | `CompanyRegistrationService` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-165** | `CompanyRegistrationService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-166** | `CompanyRegistrationWorkflowService` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-167** | `CompanyRegistrationWorkflowService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-170** | `CompanyVerificationStatusSynchronizationService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-175** | `RoleActivationService` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-176** | `RoleActivationService` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-183** | `CompanyBrandingServiceImpl` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-186** | `CompanyContextServiceImpl` | Company (hyrrapp-company-service) | `UserPreferenceRepository` | `UserPreference` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-188** | `CompanyJobServiceImpl` | Company (hyrrapp-company-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-191** | `CompanyProfileServiceImpl` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-198** | `CompanyTeamServiceImpl` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-199** | `CompanyTeamServiceImpl` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-203** | `CompanyTenantServiceImpl` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-204** | `CompanyTenantServiceImpl` | Company (hyrrapp-company-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-205** | `CompanyVerificationContractServiceImpl` | Company (hyrrapp-company-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-251** | `RelationshipIntegrityServiceImpl` | Social (hyrrapp-social-service) | `ModerationReportRepository` | `ModerationReport` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-253** | `HiringManagerController` | Company (hyrrapp-company-service) | `JobApplicationRepository` | `JobApplication` | Application (hyrrapp-application-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-272** | `IntegrationAuthorizationServiceImpl` | Governance (hyrrapp-governance-service) | `CompanyRolePermissionRepository` | `CompanyRolePermission` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-332** | `CareerIntelligenceServiceImpl` | Recommendation (hyrrapp-recommendation-service) | `SkillRepository` | `Skill` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-333** | `CareerIntelligenceServiceImpl` | Recommendation (hyrrapp-recommendation-service) | `UserSkillRepository` | `UserSkill` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-351** | `InterviewPrepRecommendationServiceImpl` | Recommendation (hyrrapp-recommendation-service) | `InterviewPrepChecklistRepository` | `InterviewPrepChecklist` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-400** | `RecruiterController` | Application (hyrrapp-application-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-401** | `RecruiterController` | Application (hyrrapp-application-service) | `InterviewRepository` | `Interview` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-406** | `RecruiterController` | Application (hyrrapp-application-service) | `CalendarEventRepository` | `CalendarEvent` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-412** | `RecruiterController` | Application (hyrrapp-application-service) | `InterviewStatusHistoryRepository` | `InterviewStatusHistory` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-430** | `JobSearchServiceImpl` | Search/Analytics (hyrrapp-search-service) | `UserSavedJobRepository` | `UserSavedJob` | Recommendation (hyrrapp-recommendation-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-441** | `SuperAdminCompanyServiceImpl` | Governance (hyrrapp-governance-service) | `CompanyDocumentRepository` | `CompanyDocument` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-444** | `SuperAdminModerationServiceImpl` | Governance (hyrrapp-governance-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-445** | `SuperAdminServiceImpl` | Governance (hyrrapp-governance-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-451** | `AdminUserController` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-464** | `OnboardingServiceImpl` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-469** | `ProfileGovernanceServiceImpl` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-471** | `ProfileGovernanceServiceImpl` | Profile (hyrrapp-profile-service) | `SuperAdminAuditLogRepository` | `SuperAdminAuditLog` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-473** | `ProfileServiceImpl` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-475** | `UserDataLifecycleServiceImpl` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-477** | `UserServiceImpl` | Profile (hyrrapp-profile-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-481** | `WebhookEndpointServiceImpl` | Notification (hyrrapp-notification-service) | `WebhookConfigRepository` | `WebhookConfig` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |
| **RACC-482** | `WebhookEndpointServiceImpl` | Notification (hyrrapp-notification-service) | `IntegrationLogRepository` | `IntegrationLog` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_WRITE` | **BLOCKER** (Single-writer violation) |

---

## 3. Representative Cross-Domain Read Injections

| Access ID | Calling Class | Calling Domain | Target Repository | Target Entity | Target Domain | Access Type | Decoupling Approach |
|---|---|---|---|---|---|---|---|
| **RACC-007** | `TenantAuthorizationServiceImpl` | Other (common) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-008** | `TenantAuthorizationServiceImpl` | Other (common) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-009** | `TenantAuthorizationServiceImpl` | Other (common) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-010** | `TenantAuthorizationServiceImpl` | Other (common) | `UserPreferenceRepository` | `UserPreference` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-012** | `CanonicalAnalyticsController` | Search/Analytics (hyrrapp-search-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-013** | `CanonicalAnalyticsController` | Search/Analytics (hyrrapp-search-service) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-014** | `AnalyticsExportServiceImpl` | Search/Analytics (hyrrapp-search-service) | `JobApplicationRepository` | `JobApplication` | Application (hyrrapp-application-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-015** | `AnalyticsExportServiceImpl` | Search/Analytics (hyrrapp-search-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-016** | `AnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-017** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-018** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `JobApplicationRepository` | `JobApplication` | Application (hyrrapp-application-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-019** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `InterviewRepository` | `Interview` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-020** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-021** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-022** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `SubscriptionRepository` | `SubscriptionEntity` | Billing (hyrrapp-billing-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-023** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `SubscriptionPlanRepository` | `SubscriptionPlanEntity` | Billing (hyrrapp-billing-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-024** | `RecruitmentAnalyticsServiceImpl` | Search/Analytics (hyrrapp-search-service) | `PaymentTransactionRepository` | `PaymentTransactionEntity` | Billing (hyrrapp-billing-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-025** | `ReportServiceImpl` | Search/Analytics (hyrrapp-search-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-026** | `ApplicationRecruiterAuthorization` | Application (hyrrapp-application-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-027** | `ApplicationPipelineServiceImpl` | Application (hyrrapp-application-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-028** | `JobApplicationServiceImpl` | Application (hyrrapp-application-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-030** | `JobApplicationServiceImpl` | Application (hyrrapp-application-service) | `UserDocumentRepository` | `UserDocument` | Profile (hyrrapp-profile-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-031** | `RecruitmentPipelineServiceImpl` | Application (hyrrapp-application-service) | `UserRepository` | `User` | IAM (hyrrapp-identity-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-032** | `RecruitmentPipelineServiceImpl` | Application (hyrrapp-application-service) | `CompanyRepository` | `Company` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-033** | `RecruitmentPipelineServiceImpl` | Application (hyrrapp-application-service) | `JobPostingRepository` | `JobPosting` | Governance (hyrrapp-governance-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-034** | `RecruitmentPipelineServiceImpl` | Application (hyrrapp-application-service) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-035** | `RecruitmentPipelineServiceImpl` | Application (hyrrapp-application-service) | `InterviewRepository` | `Interview` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-036** | `CustomUserDetailsService` | IAM (hyrrapp-identity-service) | `CompanyMemberRepository` | `CompanyMember` | Company (hyrrapp-company-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-037** | `CalendarActionHandler` | Governance (hyrrapp-governance-service) | `InterviewRepository` | `Interview` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
| **RACC-039** | `CalendarFollowUpActionHandler` | Governance (hyrrapp-governance-service) | `CalendarRepository` | `Calendar` | Interview (hyrrapp-interview-service) | `CROSS_DOMAIN_READ` | Synchronous REST client or asynchronous event consumer |
