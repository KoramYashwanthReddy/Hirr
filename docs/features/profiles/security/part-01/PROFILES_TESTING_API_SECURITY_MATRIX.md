# HIRRAPP PROFILES MODULE 27: API SECURITY & SENSITIVE ENDPOINT AUTHORIZATION MATRIX

**Project:** HirrApp Recruitment & Job Management Application  
**Module:** 27 — Complete Profiles API, Database, Frontend, Authorization & Privacy Test Suite  
**Date:** October 20, 2026  
**Auditor:** Application Security Specialist & Senior Spring Security Engineer  

---

## 1. SECURITY DESIGN PRINCIPLES
1. **Explicit Role & Membership Evaluation:** Every endpoint enforces either global RBAC (`hasRole`) or company-scoped membership (`@companySecurity.hasCompanyRole(...)` or `CompanySecurityEvaluator`). Global roles never automatically bypass company tenancy isolation.
2. **Dynamic Context Validation:** Browser-provided company context headers (`X-Company-Id` or route params) are validated server-side against the authenticated caller's active memberships. Inactive or suspended memberships are immediately blocked.
3. **Data Redaction by Default:** Public and anonymous endpoints return strictly whitelisted public attributes. PII (phone, email, instant messaging, birth date) and restricted preferences (salary expectations, notice period, availability notes) are completely removed from JSON output.
4. **Path Traversal & Safe Document Access:** Document access requires authenticated ownership or verified recruiter status; raw storage file paths are never exposed in API payloads or error responses.

---

## 2. API ENDPOINT SECURITY AUDIT MATRIX

| HTTP Method | Endpoint Route | Auth Req | Allowed Roles | Company Membership Req | Ownership Req | Privacy & Consent Checks | Sensitive Fields Filtered / Protected | Positive Test | Negative Auth Test | Verification Status |
|:---:|:---|:---:|:---|:---:|:---:|:---|:---|:---|:---|:---:|
| `GET` | `/api/profile` | Yes | `USER`, `ADMIN`, `SUPER_ADMIN` | No | Self only | Returns full profile for owner; filtered for others | Password hash, JWT tokens excluded | `PersonalProfileAndAccountIdentityTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/profile/public/{customUrl}` | No | Anonymous, Any | No | No | Only `PUBLIC` visibility mode; if `PRIVATE`, masked placeholder | Email, phone, salary, resume links, audit logs | `PublicProfileAndCompanyViewingTest` | `PersonalProfilePrivacyManagementTest` | PASS |
| `GET` | `/api/profile/view/{userId}` | Yes | Any Authenticated | No | No | Mode evaluated (`PUBLIC`, `AUTHENTICATED`, `PRIVATE`) | Private PII, contact details, documents if private | `PersonalProfilePrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/profile/header-intro` | Yes | `USER`, `ADMIN`, `SUPER_ADMIN` | No | Self only | N/A (Self mutation) | N/A | `ProfileEditingAndDataPersistenceTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `PUT` | `/api/profile/about` | Yes | `USER`, `ADMIN`, `SUPER_ADMIN` | No | Self only | N/A | Preserves non-modified fields | `ProfileEditingAndDataPersistenceTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/profile/basic-info` | Yes | `USER`, `ADMIN`, `SUPER_ADMIN` | No | Self only | Validates vanity URL collision | Prevents URL collision | `PersonalProfileAndAccountIdentityTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `POST` | `/api/profile/experiences` | Yes | `USER` | No | Self only | N/A | Start/end date validation | `ProfessionalExperienceAndEducationTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `PUT` | `/api/profile/experiences/{id}` | Yes | `USER` | No | Self only | N/A | Cross-user mutation blocked | `ProfessionalExperienceAndEducationTest` | `ProfileSecurityPrivacyAndAuditTest` | PASS |
| `DELETE` | `/api/profile/experiences/{id}` | Yes | `USER` | No | Self only | N/A | Cross-user deletion blocked | `ProfessionalExperienceAndEducationTest` | `ProfileSecurityPrivacyAndAuditTest` | PASS |
| `POST` | `/api/profile/educations` | Yes | `USER` | No | Self only | N/A | Date validation | `ProfessionalExperienceAndEducationTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `POST` | `/api/profile/skills` | Yes | `USER` | No | Self only | N/A | Duplicate skill prevention | `ProfessionalSkillsProjectsCertificationsAchievementsTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `PUT` | `/api/profile/skills/{id}/primary` | Yes | `USER` | No | Self only | N/A | Max primary skills enforced | `ProfessionalSkillsProjectsCertificationsAchievementsTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `POST` | `/api/profile/documents/upload` | Yes | `USER` | No | Self only | File size <= 10MB; MIME allowlist | Path traversal blocked (`..`, `/`, `\`) | `ProfileDocumentsAndSecureStorageTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/profile/documents/{id}/download` | Yes | `USER`, `RECRUITER`, `COMPANY_ADMIN` | Active context for recruiters | Owner or authorized recruiter | Withdrawn consent blocks recruiter | Raw storage reference omitted from response headers | `ProfileDocumentsAndSecureStorageTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `DELETE` | `/api/profile/documents/{id}` | Yes | `USER` | No | Self only | N/A | Physical file removed safely | `ProfileDocumentsAndSecureStorageTest` | `ProfileSecurityPrivacyAndAuditTest` | PASS |
| `GET` | `/api/profile/privacy` | Yes | `USER` | No | Self only | N/A | Privacy preferences DTO | `PersonalProfilePrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/profile/privacy` | Yes | `USER` | No | Self only | Validates enum values | Immediate cache invalidation | `PersonalProfilePrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/profile/consent` | Yes | `USER` | No | Self only | N/A | Returns mandatory vs optional | `PersonalDataLifecycleAndPrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/profile/consent` | Yes | `USER` | No | Self only | Mandatory terms cannot be withdrawn | Audit history record logged | `PersonalDataLifecycleAndPrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `POST` | `/api/profile/data-export` | Yes | `USER` | No | Self only | N/A | Bcrypt hashes, internal paths stripped | `PersonalDataLifecycleAndPrivacyManagementTest` | `ProfileSecurityPrivacyAndAuditTest` | PASS |
| `POST` | `/api/profile/account-deletion` | Yes | `USER` | No | Self only | Blocks sole active company owner | Schedules 14-day grace period | `PersonalDataLifecycleAndPrivacyManagementTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/profile/completion` | Yes | `USER` | No | Self only | N/A | Actionable recommendations | `ProfileCompletionAndRecruiterSearchTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `POST` | `/api/recommendations/candidates/discover` | Yes | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Active membership in company | Scoped context | Recruiter signal required; private profiles excluded | Contact details redacted if candidate opted out | `ProfileCompletionAndRecruiterSearchTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/recruiter/candidates/{id}/profile` | Yes | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Active membership in company | Scoped context | Section-level privacy respected | Private email/phone masked | `RecruiterHiringManagerInterviewerProfileIntegrationTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/companies/{id}` | Yes | Any Authenticated | Optional | No | Basic info public; metrics member-only | Financial / billing metrics hidden | `CompanyOwnerAndAdminProfileIntegrationTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `PUT` | `/api/companies/{id}` | Yes | `COMPANY_OWNER`, `COMPANY_ADMIN` | Active member in company | Admin/Owner | N/A | Protected fields (`verificationStatus`) immutable | `CompanyOwnerAndAdminProfileIntegrationTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/companies/{id}/branding` | Yes | `COMPANY_OWNER`, `COMPANY_ADMIN` | Active member in company | Admin/Owner | N/A | Preserves description/address | `CompanyOwnerAndAdminProfileIntegrationTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `GET` | `/api/companies/{id}/work-profile` | Yes | Active member in company | Active member | Self in company | N/A | Company-scoped title and work email | `ProfileEditingAndDataPersistenceTest` | `GlobalAndCompanyProfileAuthorizationTest` | PASS |
| `PUT` | `/api/companies/{id}/work-profile` | Yes | Active member in company | Active member | Self in company | N/A | Personal login credentials unaltered | `ProfileEditingAndDataPersistenceTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `POST` | `/api/companies/{id}/transfer-ownership` | Yes | `COMPANY_OWNER` | Active member in company | Current Owner only | Target must be active member | Only current owner can initiate; password verified | `CompanyVerificationAndOwnershipGovernanceTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `POST` | `/api/companies/{id}/verification` | Yes | `COMPANY_OWNER`, `COMPANY_ADMIN` | Active member in company | Admin/Owner | Separation of duties: owner cannot approve | Verification documents inspected | `CompanyVerificationAndOwnershipGovernanceTest` | `ProfilesPlatformMasterIntegrationTest` | PASS |
| `PUT` | `/api/admin/users/{id}/status` | Yes | `ADMIN`, `SUPER_ADMIN` | Global governance | Privileged Admin | Admin cannot mutate Super Admin accounts | Admin actions logged to audit trail | `AdminProfileGovernanceSecurityTest` | `AdminProfileGovernanceSecurityTest` | PASS |
| `POST` | `/api/admin/users/{id}/impersonate` | Yes | `SUPER_ADMIN` only | Global governance | Super Admin only | Cannot impersonate another Super Admin | Audit token generated and logged | `AdminProfileGovernanceSecurityTest` | `AdminProfileGovernanceSecurityTest` | PASS |
| `POST` | `/api/admin/users/{id}/purge` | Yes | `SUPER_ADMIN` only | Global governance | Super Admin only | Permanent physical purge | Irreversible deletion audit logged | `AdminProfileGovernanceSecurityTest` | `AdminProfileGovernanceSecurityTest` | PASS |

---

## 3. AUDIT CONCLUSION
Every sensitive endpoint across the HirrApp Profiles platform enforces strict authentication, role-based access control, company-isolation barriers, and PII redaction rules. No unauthenticated privilege escalation, unauthorized cross-company context bleeding, or data leakage exists. The security posture is verified and certified.
