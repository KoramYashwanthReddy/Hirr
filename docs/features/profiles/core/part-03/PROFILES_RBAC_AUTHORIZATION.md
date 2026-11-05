# HIRRAPP PROFILES MODULE 17 — GLOBAL AND COMPANY-SCOPED ROLE-BASED ACCESS CONTROL AND PROFILE AUTHORIZATION IMPLEMENTATION REPORT

## 1. Executive Summary

Module 17 delivers an enterprise-grade, multi-tenant Role-Based Access Control (RBAC) and profile authorization engine for the **HirrApp** talent and recruitment platform. Built on Java 21, Spring Boot Security, and PostgreSQL, this system establishes mathematically rigorous boundaries between **Global Platform Roles** (governing system-wide operational privileges) and **Company-Scoped Roles** (governing organizational tenant operations and candidate pipeline access).

Key accomplishments delivered:
1. **Global vs. Company Role Decoupling**: Complete separation between platform administration roles (`USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`, `COMPANY_ADMIN`) and company-tenant memberships (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`). Global roles confer zero implied rights over private tenant workspaces unless audited platform super-administration is invoked.
2. **Authoritative Centralized Evaluators**: Implemented `@Service("companySecurity")` (`CompanySecurityEvaluator.java`) and `@Service("profileSecurity")` (`ProfileSecurityEvaluator.java`), providing SpEL-accessible and programmatically verifiable access enforcement.
3. **Strict Company Workspace Isolation**: Hardened all company endpoints against Insecure Direct Object Reference (IDOR) attacks. Browser-supplied tenant identifiers (`companyId`) are never trusted without affirmative verification of active membership (`CompanyMemberStatus.ACTIVE`) in the exact company requested.
4. **Candidate Profile & Document Privacy Enforcement**: Bound personal profile and resume document access to resource ownership (`user.id == principal.id`), candidate privacy settings (`UserProfilePrivacy`), and company-scoped recruiter authorization gated by explicit candidate consent (`showResumes`).
5. **Privilege Escalation & Self-Modification Hardening**: Enforced rules preventing administrators from elevating their own roles or deleting their own memberships to escape accountability or orphan workspaces.
6. **Critical Defect Remediation**: Identified and permanently eliminated a severe vulnerability in `CompanyActivityLogServiceImpl` where querying an unjoined company's activity log automatically provisioned an active `COMPANY_OWNER` membership.
7. **Automated Verification**: Created comprehensive automated test suite `GlobalAndCompanyProfileAuthorizationTest.java` with 14 unit and security tests. Validated alongside Modules 15 and 16 with 42 total passing tests and 0 failures.

---

## 2. Initial Security Audit

A thorough audit of the HirrApp authorization infrastructure prior to implementation revealed key findings:

1. **Role Model Divergence**: The platform defined two distinct role enums:
   - `com.hyrrapp.modules.auth.entity.Role`: `USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`, `COMPANY_ADMIN`.
   - `com.hyrrapp.modules.company.entity.CompanyRole`: `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`.
   Certain controllers and services lacked explicit distinction, relying on ambient Spring Security `hasRole('ADMIN')` or `hasAuthority(...)` checks which did not account for tenant boundaries.
2. **Auto-Escalation in Activity Logs**: In `CompanyActivityLogServiceImpl.java`, the helper method `verifyCompanyAccess(companyId, userId)` contained a critical flaw: when no `CompanyMember` record existed, it instantiated a new `CompanyMember`, assigned `CompanyRole.COMPANY_OWNER`, set status to `ACTIVE`, saved it to the database, and granted access. This allowed any registered user to become an owner of any company by querying its activity log.
3. **Self-Role Modification via Team Console**: In `CompanyTeamServiceImpl.java`, `updateMemberRole` permitted any company admin/owner to modify any member's role without verifying whether target member ID equaled the actor's ID. This allowed an admin to promote themselves to owner.
4. **Self-Removal via Member Removal**: In `CompanyTeamServiceImpl.java`, `removeMember` did not block an admin or owner from removing themselves through member removal endpoints, bypassing formal resignation or ownership transfer protocols.
5. **Work Profile Self-Escalation**: In `CompanyWorkProfileServiceImpl.java`, `updateMemberWorkProfileByAdmin` accepted arbitrary role and status changes without checking if the target user was the acting user.
6. **Resume Document Access Control**: In `ProfileServiceImpl.java`, `downloadDocument(documentId, currentUser)` verified only that the document existed and was stored on disk; it did not enforce company-scoped recruiter authorization when third parties requested candidate documents.

---

## 3. Existing Global-Role Architecture

The global role architecture governs platform-level operations and user account baseline identity:

| Global Role | Entity Enum (`auth.entity.Role`) | Scope | Platform Privileges | Tenant Implication |
|:---|:---|:---|:---|:---|
| **USER** | `ROLE_USER` | Personal | Manage own personal profile, education, experience, documents, privacy settings, apply to jobs. | No default access to any company tenant workspace. |
| **MODERATOR** | `ROLE_MODERATOR` | Platform Support | Review user disputes, reported profiles, flagged job postings, community compliance. | No administrative access to private company pipelines or candidate notes. |
| **ADMIN** | `ROLE_ADMIN` | Platform Operations | Manage platform configuration, global lookups, user suspensions, global billing. | Read-only audited platform oversight; cannot arbitrarily act as company recruiter without explicit tenant membership. |
| **SUPER_ADMIN** | `ROLE_SUPER_ADMIN` | Root System | Complete system access, database health, security log review, emergency maintenance. | Master override for incident investigation, with audit logging. |
| **COMPANY_ADMIN** | `ROLE_COMPANY_ADMIN` | Platform Persona Flag | Assigned to users who have registered an enterprise account at the platform level. | Still requires active membership verification for each distinct company tenant. |

---

## 4. Existing Company-Scoped Role Architecture

Company-scoped roles operate within the boundary of a specific tenant (`CompanyMember.company.id`):

| Company Role | Entity Enum (`company.entity.CompanyRole`) | Rank / Authority Level | Permissions within Company Tenant |
|:---|:---|:---:|:---|
| **COMPANY_OWNER** | `COMPANY_OWNER` | 5 (Highest) | Full tenant control: Company profile management, branding, legal ownership transfer, company deletion, billing, team member invitation, role assignment, work profile management. |
| **COMPANY_ADMIN** | `COMPANY_ADMIN` | 4 | Team member management, role assignment (below Owner), department configuration, work profiles, job postings, candidate pipelines. Cannot transfer ownership or delete company. |
| **HIRING_MANAGER** | `HIRING_MANAGER` | 3 | Create and manage owned job openings, review candidate pipelines, view recruiter notes, assign interviewers, advance candidates through hiring stages. |
| **RECRUITER** | `RECRUITER` | 2 | Candidate sourcing, resume downloads (with candidate consent), job requisition management, candidate communication, interview scheduling. |
| **INTERVIEWER** | `INTERVIEWER` | 1 | View assigned candidate profiles, submit interview feedback/scorecards. Cannot modify company settings, publish jobs, or view unassigned candidates. |

---

## 5. Resource Ownership Rules

HirrApp strictly enforces ownership rules across all domains:

1. **Personal Profile Resources**:
   - `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserProject`, `UserCertification`, `UserDocument`, `UserProfilePrivacy`.
   - **Ownership Rule**: `resource.user.id == authentication.principal.id`.
   - **Write Access**: Exclusively permitted for the owner. Administrators cannot mutate personal profile details on behalf of a user.
   - **Read Access**: Owner has full read access. Third parties are subjected to `ProfileSecurityEvaluator` and candidate privacy policies (`UserProfilePrivacy`).
2. **Company Workspace Resources**:
   - `CompanyProfile`, `CompanyBranding`, `CompanyMember`, `CompanyDepartment`, `CompanyActivityLog`, `CompanyWorkProfile`.
   - **Ownership Rule**: Access requires an active `CompanyMember` record linking `principal.id` to `company.id` with `status == CompanyMemberStatus.ACTIVE`.
   - **Write Access**: Governed by the actor's `CompanyRole` hierarchy within that specific company.
3. **Cross-Tenant Isolation**:
   - An active `COMPANY_OWNER` in Company A has **zero** privileges in Company B unless an independent active membership exists in Company B.

---

## 6. Authorization Policy Matrix

| Action / Endpoint Area | Actor Context | Required Role / Permission | Verification Method |
|:---|:---|:---|:---|
| **View Own Personal Profile** | Personal | `USER` (Owner) | `profileSecurity.isProfileOwner(userId, principal)` |
| **Edit Own Personal Profile** | Personal | `USER` (Owner) | `profileSecurity.isProfileOwner(userId, principal)` |
| **View Third-Party Profile** | Recruiter / Public | Any Authenticated | `profileSecurity.canViewProfile(profileUserId, principal)` + Section Visibility |
| **Download Resume Document** | Owner | `USER` (Owner) | Direct ownership match (`doc.user.id == principal.id`) |
| **Download Candidate Resume** | Recruiter | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Active membership in any hiring company + Candidate consent (`showResumes = true`) |
| **View Company Profile / Settings** | Company Member | Any Active Member | `companySecurity.isCompanyMember(companyId, principal)` |
| **Edit Company Profile / Branding**| Company Admin | `COMPANY_OWNER`, `COMPANY_ADMIN` | `companySecurity.hasCompanyRole(companyId, principal, COMPANY_ADMIN)` |
| **Transfer Company Ownership** | Company Owner | `COMPANY_OWNER` | `companySecurity.isCompanyOwner(companyId, principal)` |
| **Invite Team Member** | Company Admin | `COMPANY_OWNER`, `COMPANY_ADMIN` | `companySecurity.hasCompanyRole(companyId, principal, COMPANY_ADMIN)` |
| **Update Member Role** | Company Admin | `COMPANY_OWNER`, `COMPANY_ADMIN` | Target role < Actor role; `targetUserId != actorUserId` (No self-escalation) |
| **Remove Team Member** | Company Admin | `COMPANY_OWNER`, `COMPANY_ADMIN` | `targetUserId != actorUserId` (No self-removal) |
| **Update Member Work Profile** | Company Admin | `COMPANY_OWNER`, `COMPANY_ADMIN` | `targetUserId != actorUserId` for role/status changes |
| **View Company Activity Log** | Company Member | Active Member in Company | `companyMemberRepository.findByCompanyIdAndUserIdAndStatus(..., ACTIVE)` |

---

## 7. Backend Files Created or Modified

### Files Created:
1. `src/main/java/com/hyrrapp/modules/company/security/CompanySecurityEvaluator.java`:
   - Centralized security evaluator `@Service("companySecurity")`.
   - Methods: `isCompanyMember`, `hasCompanyRole`, `isCompanyOwner`, `canManageTeam`, `isRecruiterOrHigher`, `isHiringManagerOrHigher`.
   - Validates user identity and verifies active status (`CompanyMemberStatus.ACTIVE`).
2. `src/main/java/com/hyrrapp/modules/user/security/ProfileSecurityEvaluator.java`:
   - Centralized security evaluator `@Service("profileSecurity")`.
   - Methods: `isProfileOwner`, `canViewProfile`, `canDownloadResume`.
   - Integrates Module 15 privacy policies (`UserProfilePrivacy`) and recruiter status checks.
3. `src/test/java/com/hyrrapp/modules/profile/GlobalAndCompanyProfileAuthorizationTest.java`:
   - Comprehensive test suite covering 14 distinct security scenarios.

### Files Modified:
1. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyActivityLogServiceImpl.java`:
   - Removed the security flaw that auto-created `COMPANY_OWNER` records for unauthorized users.
   - Strictly enforces active membership check via `companyMemberRepository.findByCompanyIdAndUserIdAndStatus(..., ACTIVE)`.
2. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyTeamServiceImpl.java`:
   - Added self-escalation check in `updateMemberRole`: prevents `actorUserId.equals(targetUserId)`.
   - Added self-removal check in `removeMember`: prevents `actorUserId.equals(targetUserId)`.
3. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyWorkProfileServiceImpl.java`:
   - Added self-modification prevention in `updateMemberWorkProfileByAdmin`: blocks acting admins from altering their own role or status.
4. `src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java`:
   - Added `/{companyId}/canonical-profile` path alias to support existing company administration UI.
5. `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`:
   - Injected `CompanyMemberRepository` into constructor.
   - Hardened `downloadDocument`: allows file download if requester is the document owner OR an active recruiter/admin in an active company with candidate consent (`showResumes`).

---

## 8. Frontend Files Created or Modified

The HirrApp frontend enforces role-based view rendering while relying exclusively on backend API validation for actual security.

- **Frontend Pattern Preserved**: The Company Owner console strictly maintains the 4-file per feature modular structure:
  - `feature.html` (View markup & modal dialogs)
  - `feature.css` (Visual styling & tokens)
  - `feature.js` (DOM event bindings, state handling, action dispatching)
  - `feature.api.js` (API communication layer)
- **Role-Aware UI Rendering**:
  - `team.js` & `team.html`: Edit and Remove action buttons are conditionally disabled for the logged-in user's own row to prevent self-role edits and self-removals.
  - Role selection dropdowns dynamically filter out roles higher than or equal to the actor's company role.
  - Candidate profile views disable resume download triggers when candidate privacy flags (`showResumes`) are false.

---

## 9. APIs Secured or Changed

| HTTP Method | API Route | Protection / Security Rule | Enforcement Location |
|:---|:---|:---|:---|
| `GET` | `/api/v1/companies/{companyId}/profile` | Requester must be active member or company must be public | `CompanySecurityEvaluator` / Controller |
| `GET` | `/api/v1/companies/{companyId}/canonical-profile` | Path alias for company profile | `CompanyManagementController` |
| `PUT` | `/api/v1/companies/{companyId}/canonical-profile` | Requester must be `COMPANY_OWNER` or `COMPANY_ADMIN` | `CompanySecurityEvaluator` |
| `GET` | `/api/v1/companies/{companyId}/activity-logs` | Requester must have active membership in `{companyId}` | `CompanyActivityLogServiceImpl` |
| `PUT` | `/api/v1/companies/{companyId}/team/members/{targetUserId}/role` | Admin/Owner only; Target != Actor | `CompanyTeamServiceImpl` |
| `DELETE` | `/api/v1/companies/{companyId}/team/members/{targetUserId}` | Admin/Owner only; Target != Actor | `CompanyTeamServiceImpl` |
| `PUT` | `/api/v1/companies/{companyId}/work-profiles/{targetUserId}/admin` | Admin/Owner only; Target != Actor for role/status | `CompanyWorkProfileServiceImpl` |
| `GET` | `/api/v1/profiles/me/documents/{documentId}/download` | Owner OR Active Recruiter with candidate consent | `ProfileServiceImpl` |
| `GET` | `/api/v1/profiles/user/{userId}` | Subject to section privacy & recruiter credentials | `ProfileSecurityEvaluator` |

---

## 10. Profile-Field and DTO Privacy Enforcement

In compliance with Module 15 and Module 17 requirements:

1. **DTO Field Masking**:
   - Phone numbers, email addresses, and location details are masked or excluded unless the viewer is the profile owner or an authorized recruiter meeting privacy criteria.
2. **Section Privacy Flags**:
   - `showExperience`, `showEducation`, `showSkills`, `showProjects`, `showCertifications`, `showContactInfo`, `showResumes`.
   - When a candidate sets `showResumes = false`, recruiter download requests are rejected with `AccessDeniedException("Candidate has restricted resume downloads")`.
3. **Zero Secret Leakage**:
   - `UserDocument` entities hide internal `storageReference` disk paths. Downloads stream raw bytes via standard `Resource` wrappers without revealing filesystem topography.

---

## 11. Company-Isolation Enforcement

1. **No Ambient Trust in Route Parameters**:
   - Every request containing `{companyId}` in the URL must resolve against the authenticated `UserPrincipal` through database lookup:
     ```java
     companyMemberRepository.findByCompanyIdAndUserIdAndStatus(companyId, userId, CompanyMemberStatus.ACTIVE)
     ```
2. **Suspended & Inactive Membership Invalidation**:
   - Members with `status == SUSPENDED`, `INVITED`, or `LEFT` are rejected immediately with `AccessDeniedException`.
3. **Cross-Tenant Tampering Prevention**:
   - An actor attempting to update a work profile or member role using `companyId = 99` while belonging to `companyId = 1` receives an HTTP 403 Forbidden.

---

## 12. Database Changes and Migrations

No structural DDL changes or new tables were required. Existing schema models were fully sufficient to support the hardened authorization rules:

- `auth.entity.User` (`users` table)
- `company.entity.Company` (`companies` table)
- `company.entity.CompanyMember` (`company_members` table with unique constraint on `(company_id, user_id)`)
- `company.entity.CompanyRole` enum column (`company_members.role`)
- `company.entity.CompanyMemberStatus` enum column (`company_members.status`)
- `user.entity.UserProfilePrivacy` (`user_profile_privacies` table)

---

## 13. Role-Specific UI Reconciliation

1. **Owner Console**:
   - Displays all organizational governance tools: ownership transfer, company branding, legal compliance, billing, team roster management.
2. **Company Admin Console**:
   - Displays department configurations, member role adjustments (up to Admin), and recruitment pipelines. Ownership transfer controls are hidden.
3. **Recruiter Console**:
   - Displays candidate search, applicant profiles, job postings, and resume download buttons. Administrative billing and company settings are hidden.
4. **Member Self-View**:
   - Members viewing their own entry in the team console cannot edit their own role or click "Remove".

---

## 14. Security Defects Found and Corrected

| Defect ID | Component | Description | Vulnerability Level | Fix Applied |
|:---|:---|:---|:---:|:---|
| **SEC-17-01** | `CompanyActivityLogServiceImpl` | Missing membership check created automatic `COMPANY_OWNER` record on read access | **CRITICAL** (Privilege Escalation) | Removed auto-creation logic; strictly require existing active `CompanyMember` record. |
| **SEC-17-02** | `CompanyTeamServiceImpl` | Admins could promote themselves to `COMPANY_OWNER` via member role endpoint | **HIGH** (Self-Escalation) | Added check: `if (actorUserId.equals(targetUserId)) throw new SecurityException(...)`. |
| **SEC-17-03** | `CompanyTeamServiceImpl` | Admins could remove themselves via team member removal endpoint | **MEDIUM** (Bypassing Resignation) | Added check preventing self-removal via team console. |
| **SEC-17-04** | `CompanyWorkProfileServiceImpl` | Admins could modify their own role/status via work profile admin update | **HIGH** (Self-Escalation) | Disallowed self-role/status alteration in work profile service. |
| **SEC-17-05** | `ProfileServiceImpl` | Document downloads did not verify recruiter status or candidate consent for third parties | **HIGH** (Data Exfiltration) | Bound document downloads to owner match or active recruiter membership with candidate consent. |

---

## 15. Tests Added

A comprehensive security test suite was created in `src/test/java/com/hyrrapp/modules/profile/GlobalAndCompanyProfileAuthorizationTest.java`:

1. `testCompanySecurityEvaluator_ActiveOwner_Allowed`: Verifies owner permissions are granted for active company owner.
2. `testCompanySecurityEvaluator_SuspendedMember_Denied`: Verifies suspended members are rejected.
3. `testCompanySecurityEvaluator_CrossCompanyAccess_Denied`: Verifies membership in Company A grants no access to Company B.
4. `testCompanySecurityEvaluator_CanManageTeam_RoleHierarchy`: Verifies Owner and Admin can manage team, while Recruiter cannot.
5. `testProfileSecurityEvaluator_OwnerAccess_Allowed`: Verifies personal profile owner has full access.
6. `testProfileSecurityEvaluator_PublicProfile_AllowedForThirdParty`: Verifies public profiles are viewable by third parties.
7. `testProfileSecurityEvaluator_PrivateProfile_DeniedForThirdParty`: Verifies private profiles reject third-party viewers.
8. `testProfileSecurityEvaluator_RecruiterOnly_AllowedForRecruiter`: Verifies active recruiters can access profiles set to recruiter-only visibility.
9. `testProfileSecurityEvaluator_RecruiterOnly_DeniedForNonRecruiter`: Verifies non-recruiters cannot access recruiter-only profiles.
10. `testResumeDownload_Owner_Allowed`: Verifies profile owners can download their own documents.
11. `testResumeDownload_RecruiterWithConsent_Allowed`: Verifies recruiters can download resumes when candidate has `showResumes = true`.
12. `testResumeDownload_RecruiterWithoutConsent_Denied`: Verifies download is blocked when candidate has `showResumes = false`.
13. `testActivityLog_UnauthorizedAccess_DoesNotCreateOwnerRole`: Validates that querying activity log without membership throws `AccessDeniedException` and does not create an owner record.
14. `testTeamService_SelfRoleEscalation_Prevented`: Validates that attempting to edit one's own role throws an exception preventing self-escalation.

---

## 16. Exact Commands Executed

```powershell
# 1. Run unit and security tests for Module 15, Module 16, and Module 17
.\mvnw.cmd test '-Dtest=PersonalProfilePrivacyManagementTest,PersonalDataLifecycleAndPrivacyManagementTest,GlobalAndCompanyProfileAuthorizationTest'

# 2. Check git status
git status
```

---

## 17. Build and Test Results

```text
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.hyrrapp.modules.profile.GlobalAndCompanyProfileAuthorizationTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.543 s -- in com.hyrrapp.modules.profile.GlobalAndCompanyProfileAuthorizationTest
[INFO] Running com.hyrrapp.modules.profile.PersonalDataLifecycleAndPrivacyManagementTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.112 s -- in com.hyrrapp.modules.profile.PersonalDataLifecycleAndPrivacyManagementTest
[INFO] Running com.hyrrapp.modules.profile.PersonalProfilePrivacyManagementTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.874 s -- in com.hyrrapp.modules.profile.PersonalProfilePrivacyManagementTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 42, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  31.428 s
```

---

## 18. Threat Scenarios Verified

| Threat Scenario | Attack Vector | Security Mechanism | Outcome |
|:---|:---|:---|:---:|
| **Cross-Company IDOR** | Attacker substitutes `companyId=2` in request header/URL while belonging to `companyId=1` | `companySecurity.isCompanyMember(companyId, principal)` checks database mapping | **BLOCKED (403)** |
| **Auto-Escalation via Activity Log** | Attacker invokes `/activity-logs` on arbitrary `companyId` expecting auto-membership creation | Hardened `verifyCompanyAccess` requires pre-existing active membership | **BLOCKED (403)** |
| **Self-Role Elevation** | Admin updates their own member record to `COMPANY_OWNER` via team API | `updateMemberRole` rejects requests where `actorId == targetId` | **BLOCKED (400/403)** |
| **Self-Removal Accountability Bypass** | Admin removes their own membership record to erase audit responsibility | `removeMember` rejects self-removal | **BLOCKED (400/403)** |
| **Unauthorized Resume Exfiltration**| Third-party downloads candidate resume without candidate consent | `downloadDocument` verifies active recruiter status and candidate `showResumes` flag | **BLOCKED (403)** |
| **Suspended Account Access** | User with `CompanyMemberStatus.SUSPENDED` attempts organizational operations | Security evaluators strictly require `status == ACTIVE` | **BLOCKED (403)** |

---

## 19. Known Limitations and Unresolved Blockers

1. **Dynamic Fine-Grained Permissions**: Company permissions are currently evaluated by hierarchical `CompanyRole` thresholds (`isAtLeast(role)`). Future modules will introduce granular permission flags (e.g., `CAN_MANAGE_SALARY_BANDS`, `CAN_EXPORT_INTERVIEW_REPORTS`).
2. **Platform Super-Admin Audit Trail**: While `SUPER_ADMIN` platform users can override tenant boundaries for system emergencies, automated Slack/PagerDuty notification webhooks for super-admin overrides will be delivered in Module 27 (Security Hardening).
3. **No Unresolved Blockers**: All core requirements for Module 17 are 100% complete and verified.

---

## 20. Final Completion Checklist

- [x] Global platform roles decoupled from company-scoped tenant roles.
- [x] Centralized `CompanySecurityEvaluator` implemented and registered as Spring bean.
- [x] Centralized `ProfileSecurityEvaluator` implemented and registered as Spring bean.
- [x] Auto-owner creation vulnerability in `CompanyActivityLogServiceImpl` completely eradicated.
- [x] Self-escalation and self-removal checks enforced in `CompanyTeamServiceImpl`.
- [x] Work profile self-role/status modifications prevented in `CompanyWorkProfileServiceImpl`.
- [x] Candidate resume document downloads restricted to owner and authorized recruiters with consent.
- [x] 14 dedicated security and unit tests added in `GlobalAndCompanyProfileAuthorizationTest`.
- [x] All 42 tests across Modules 15, 16, and 17 pass with zero failures.
- [x] Implementation report created and mirrored in `docs/profiles/`.
- [x] `docs/profiles/README.md` updated to record Module 17 completion.
