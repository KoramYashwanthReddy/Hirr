# Database Ownership Matrix

## Canonical Table Ownership, Authoritative Writers, Isolation Schemas & Cross-Domain FK Policies

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  
**Status:** Baseline Final  

---

| Domain | Target Schema / DB | Primary Tables | Authoritative Write Owner Service | Approved Readers | Cross-Domain Reference Type | Migration Status |
|---|---|---|---|---|---|---|
| **IAM** | `iam` / `hyrrapp_iam` | `users`, `refresh_tokens`, `roles`, `permissions` | `UserService`, `AuthService` | All services via JWT/Gateway Claims | Root entity; soft `userId` (`Long`) | Monolith Managed |
| **Company & Tenant** | `company` / `hyrrapp_company` | `companies`, `company_members`, `departments`, `company_verifications` | `CompanyManagementService`, `CompanyMemberService` | Job, Application, Billing, Admin | Canonical tenant root; soft `companyId` (`Long`) | Monolith Managed |
| **Job Management** | `jobs` / `hyrrapp_jobs` | `job_postings`, `job_forms`, `job_form_versions`, `job_form_fields` | `CompanyJobService`, `DynamicJobFormService` | Application, Recommendation, Search | Soft `jobId`, `formVersionId` (`Long`) | Monolith Managed |
| **Candidate Profile** | `candidate` / `hyrrapp_profile` | `user_profiles`, `user_experiences`, `user_skills`, `user_education`, `user_documents` | `UserProfileService`, `ResumeParserService` | Recruiter, Application, Search | Soft `userId`, `resumeDocumentId` (`Long`) | Monolith Managed |
| **Job Application** | `application` / `hyrrapp_application` | `job_applications`, `application_status_history`, `candidate_evaluations`, `application_ledger` | `JobApplicationService`, `ApplicationPipelineService` | Recruiter, Interviewer, Candidate | Dual-owned: `userId` + `jobId` (`Long`) | Monolith Managed |
| **Interview & Scheduling** | `interview` / `hyrrapp_interview` | `interviews`, `interview_participants`, `interview_feedback`, `calendar_events` | `InterviewService`, `CalendarSyncService` | Recruiter, Hiring Manager, Candidate | Soft `applicationId` (`Long`) | Monolith Managed |
| **Notification & Webhooks** | `public` / `hyrrapp_notification` | `notification_events`, `webhook_deliveries` | `NotificationService`, `WebhookDeliveryService` | Internal Event Subscribers | Soft `userId`, `tenantId` (`Long`) | **Extracted Microservice** |
| **Billing & Subscriptions** | `public` / `hyrrapp_billing` | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `SubscriptionPlanService`, `InvoiceService` | Gateway, Company Owner | Soft `companyId` (`Long`) | **Extracted Microservice** |
| **Recommendation** | `recommendation` / `hyrrapp_recommendation` | `candidate_job_matches`, `recommendation_scores` | `RecommendationEngineService` | Candidate, Recruiter | Derived Read-Model Scoring Vectors | Monolith Managed |
| **Governance & Audit** | `governance` / `hyrrapp_governance` | `super_admin_audit_logs`, `compliance_records` | `SuperAdminAuditLogService` | Super Admin, Compliance Auditors | Immutable Hash-Chained Append-Only Log | Monolith Managed |
