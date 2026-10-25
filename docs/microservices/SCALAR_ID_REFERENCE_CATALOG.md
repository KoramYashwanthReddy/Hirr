# Scalar ID Reference Catalog

## Comprehensive Catalog of Canonical Scalar Identifiers & Column Mappings

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50 — Scalar IDs & Domain Reference Refactor  
**Status:** Baseline Final  

---

| Entity | Home Domain | Target Domain | Previous Association | Canonical Scalar ID Field | Type | Column Mapping | Validation Responsibility |
|---|---|---|---|---|---|---|---|
| `JobApplication` | Application | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Gateway Token (`X-User-Id`) & Auth Context |
| `JobApplication` | Application | Jobs | `@ManyToOne JobPosting job` | `jobId` / `getJobId()` | `Long` | `job_id` | Job Service API / Job Repository |
| `JobApplication` | Application | Company | `@ManyToOne Company company` | `companyId` / `getCompanyId()` | `Long` | `company_id` | Company Authorization Evaluator |
| `JobApplication` | Application | Profile | `@ManyToOne UserDocument doc` | `resumeDocumentId` | `Long` | `resume_document_id` | Profile Service (`findByIdAndUserId`) |
| `JobApplication` | Application | Jobs | `@ManyToOne JobFormVersion ver` | `formVersionId` | `Long` | `form_version_id` | Dynamic Job Form Service |
| `Interview` | Interview | Application | `@ManyToOne JobApplication app` | `applicationId` / `getApplicationId()` | `Long` | `application_id` | Application Recruiter Authorization |
| `CompanyMember` | Company | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Gateway Token & IAM Service |
| `CompanyMember` | Company | Company | `@ManyToOne Company company` | `companyId` / `getCompanyId()` | `Long` | `company_id` | Tenant Context Resolver |
| `CompanyMember` | Company | IAM | `@ManyToOne User invitedBy` | `invitedByUserId` | `Long` | `invited_by_user_id` | Security Principal Context |
| `CompanyMember` | Company | IAM | `@ManyToOne User removedBy` | `removedByUserId` | `Long` | `removed_by_user_id` | Security Principal Context |
| `UserProfile` | Profile | IAM | `@OneToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Gateway Identity Propagator |
| `UserExperience` | Profile | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Profile Security Evaluator |
| `UserSkill` | Profile | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Profile Security Evaluator |
| `UserEducation` | Profile | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Profile Security Evaluator |
| `UserDocument` | Profile | IAM | `@ManyToOne User user` | `userId` / `getUserId()` | `Long` | `user_id` | Profile Security Evaluator |
| `JobForm` | Jobs | Company | None (Scalar) | `companyId` / `getCompanyId()` | `Long` | `company_id` | Company Authorization Evaluator |
| `JobForm` | Jobs | Jobs | None (Scalar) | `jobId` / `getJobId()` | `Long` | `job_id` | Job Posting Service |
| `JobFormVersion` | Jobs | Jobs | None (Scalar) | `formId` / `getFormId()` | `Long` | `form_id` | Job Form Service |
