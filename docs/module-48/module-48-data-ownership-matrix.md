# Module 48 — Service Data Ownership Matrix

**Project:** HirrApp Enterprise Job Management & Recruitment Platform  
**Module:** 48 — Service Data Isolation, Event Consistency & Migration Recovery  
**Enforcement Engine:** `com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry`  

---

## 1. Canonical Service Data Ownership Matrix

Every database table across HirrApp has a single, authoritative domain write owner. Direct write access from another domain is strictly blocked and raises an `UnauthorizedException`.

| Table Name | Primary Schema | Canonical Domain | Single Authoritative Write Owner Service | Tenant Scoped | Tenant Key | Cross-Domain FK Policy | Current Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `users` | `iam` | `IAM` | `com.hyrrapp.modules.auth.service.UserService` | False | N/A | Shared identity root; referenced via scalar `userId` (Long) | **ENFORCED** |
| `refresh_tokens` | `iam` | `IAM` | `com.hyrrapp.modules.auth.service.RefreshTokenService` | False | N/A | Private to IAM service | **ENFORCED** |
| `companies` | `company` | `COMPANY_TENANT` | `com.hyrrapp.modules.company.service.CompanyManagementService` | True | `id` | Tenant root; referenced via scalar `companyId` (Long) | **ENFORCED** |
| `company_members` | `company` | `COMPANY_TENANT` | `com.hyrrapp.modules.company.service.CompanyMemberService` | True | `company_id` | Binds `userId` to `companyId`; tenant membership authority | **ENFORCED** |
| `company_documents` | `company` | `COMPANY_TENANT` | `com.hyrrapp.modules.company.service.CompanyTenantService` | True | `company_id` | Private tenant legal and branding files | **ENFORCED** |
| `verification_documents` | `company` | `COMPANY_TENANT` | `com.hyrrapp.modules.company.service.CompanyVerificationService` | True | `company_id` | Private company compliance and business records | **ENFORCED** |
| `job_postings` | `jobs` | `JOB_MANAGEMENT` | `com.hyrrapp.modules.company.service.CompanyJobService` | True | `company_id` | Soft FK to `companyId` | **ENFORCED** |
| `job_form_definitions` | `jobs` | `JOB_MANAGEMENT` | `com.hyrrapp.modules.jobs.form.service.DynamicJobFormService` | True | `company_id` | Dynamic job application form definitions; soft FK to `companyId` | **ENFORCED** |
| `job_form_versions` | `jobs` | `JOB_MANAGEMENT` | `com.hyrrapp.modules.jobs.form.service.DynamicJobFormService` | False | N/A | Immutable form schema snapshots referenced by job applications | **ENFORCED** |
| `user_profiles` | `candidate` | `CANDIDATE_PROFILE` | `com.hyrrapp.modules.user.service.UserProfileService` | False | N/A | Soft reference to `userId` | **ENFORCED** |
| `user_documents` | `candidate` | `CANDIDATE_PROFILE` | `com.hyrrapp.modules.candidate.service.CandidateResumeService` | False | N/A | Private candidate resume files; soft reference to `userId` | **ENFORCED** |
| `job_applications` | `application` | `APPLICATION_PIPELINE` | `com.hyrrapp.modules.application.service.JobApplicationService` | False | N/A | Dual-owned: candidate `userId` + job reference; immutable form snapshot | **ENFORCED** |
| `application_status_history`| `application` | `APPLICATION_PIPELINE` | `com.hyrrapp.modules.application.service.ApplicationPipelineService` | False | N/A | Child of `job_applications` | **ENFORCED** |
| `interviews` | `interview` | `INTERVIEW_CALENDAR` | `com.hyrrapp.modules.interview.service.InterviewService` | False | N/A | Soft reference to `applicationId` and calendar providers | **ENFORCED** |
| `candidate_job_matches` | `recommendation`| `RECOMMENDATION` | `com.hyrrapp.modules.recommendation.service.RecommendationEngineService` | False | N/A | Read-model scoring derived from candidate and job profiles | **ENFORCED** |
| `billing_subscription_plans`| `billing` | `BILLING_ENTITLEMENT` | `com.hyrrapp.modules.billing.service.SubscriptionPlanService` | False | N/A | System-wide pricing and feature matrix plans | **ENFORCED** |
| `billing_invoices` | `billing` | `BILLING_ENTITLEMENT` | `com.hyrrapp.modules.billing.invoice.service.InvoiceService` | True | `company_id` | Company billing records; soft FK to `companyId` | **ENFORCED** |
| `workspace_entitlements` | `billing` | `BILLING_ENTITLEMENT` | `com.hyrrapp.modules.billing.entitlement.WorkspaceEntitlementService` | True | `company_id` | Authoritative tenant entitlement and quota state | **ENFORCED** |
| `billing_reconciliation_runs`| `billing` | `BILLING_ENTITLEMENT` | `com.hyrrapp.modules.billing.reconciliation.BillingReconciliationService` | False | N/A | Financial audit and reconciliation records | **ENFORCED** |
| `super_admin_audit_logs` | `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService` | False | N/A | Immutable append-only administrative security logs | **ENFORCED** |
| `integration_sync_runs` | `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.modules.integration.sync.service.SynchronizationService` | True | `company_id` | External ATS and calendar synchronization history | **ENFORCED** |
| `integration_sync_checkpoints`| `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.modules.integration.sync.service.SynchronizationService` | False | N/A | Durable sync cursors and sequence numbers | **ENFORCED** |
| `outbox_events` | `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.modules.automation.service.TransactionalOutboxService` | False | N/A | Transactional outbox event publication queue | **ENFORCED** |
| `consumer_inbox` | `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.common.inbox.DefaultConsumerInboxService` | False | N/A | Consumer inbox deduplication and idempotency records | **ENFORCED** |
| `migration_ledger_records` | `governance` | `GOVERNANCE_AUDIT` | `com.hyrrapp.modules.persistence.migration.MigrationRecoveryEngine` | False | N/A | Durable database migration ledger, checkpoints, and recovery state | **ENFORCED** |

---

## 2. Invariants & Guardrail Policies

1. **Zero Cross-Service Physical Foreign Keys**: Services do not declare physical PostgreSQL foreign keys referencing tables owned by other domain schemas. All cross-domain references are stored as scalar IDs (`Long userId`, `Long companyId`, `Long jobId`, `Long formVersionId`).
2. **Scalar Reference Guard**: Verified by static analysis tests (`Module16ScalarIdAndDomainReferenceArchitectureTest`).
3. **Write-Boundary Enforcement**: Any attempt by a caller from Domain A to modify a table registered under Domain B triggers an immediate `UnauthorizedException` via `DatabaseOwnershipRegistry.validateWriteOwnership()`.
4. **Shared Library Persistence Protection**: The shared library `hyrrapp-common` and the API gateway `hyrrapp-gateway` contain zero entities, repositories, or datasource configurations (verified by `DatabaseOwnershipGuardrailTest`).
