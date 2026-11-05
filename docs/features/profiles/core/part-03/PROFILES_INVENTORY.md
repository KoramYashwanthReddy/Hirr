# HIRRAPP — PROFILES PLATFORM MODULE 01 INVENTORY
## PROFILES FILE, ENDPOINT, ENTITY, DTO, AND FORM INVENTORY

**Date:** 2026-10-19  
**Repository:** `careertrack-backend`  
**Scope:** Complete file, endpoint, entity, DTO, form, permission, and test inventory for the Profiles Platform (Modules 01–28).

---

## 1. BACKEND FILE TO RESPONSIBILITY MAPPING

| File Path | Layer | Primary Responsibility | Associated Entity / Tables | Status |
|---|---|---|---|---|
| `com/hyrrapp/modules/auth/entity/User.java` | Entity | Global user account identity, credentials, active status, global role | `users` | Active (contains redundant profile fields) |
| `com/hyrrapp/modules/auth/entity/Role.java` | Enum | Global platform role enumeration | `users.role` | Active (coexists with `CompanyRole`) |
| `com/hyrrapp/modules/user/entity/UserProfile.java` | Entity | 1:1 Personal candidate profile, headline, contact, privacy flags | `user_profiles` | Active (missing 15 columns in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserExperience.java` | Entity | Candidate employment & job history | `user_experiences` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserEducation.java` | Entity | Candidate degrees & academic history | `user_educations` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserCertification.java` | Entity | Professional certifications & licenses | `user_certifications` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserProject.java` | Entity | Portfolio projects & showcase | `user_projects` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserSkill.java` | Entity | User skill associations & proficiency | `user_skills` | Active |
| `com/hyrrapp/modules/user/entity/Skill.java` | Entity | Global skill directory | `skills` | Active |
| `com/hyrrapp/modules/user/entity/UserVolunteer.java` | Entity | Volunteer work & social causes | `user_volunteers` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserHonor.java` | Entity | Honors, awards, and recognitions | `user_honors` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserPublication.java` | Entity | Research publications & papers | `user_publications` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserPatent.java` | Entity | Filed & granted patents | `user_patents` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserTestScore.java` | Entity | Standardized test scores | `user_test_scores` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserCourse.java` | Entity | Completed vocational / academic courses | `user_courses` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserOrganization.java` | Entity | Professional organization memberships | `user_organizations` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserCause.java` | Entity | Causes supported by candidate | `user_causes` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserCareerBreak.java` | Entity | Documented career breaks | `user_career_breaks` | Active (table missing in `schema.sql`) |
| `com/hyrrapp/modules/user/entity/UserJobPreference.java` | Entity | Target job categories, salary, location, work mode | `user_job_preferences` | Active |
| `com/hyrrapp/modules/user/entity/UserCareerGoal.java` | Entity | Target career milestones | `user_career_goals` | Active |
| `com/hyrrapp/modules/superadmin/entity/Company.java` | Entity | Enterprise tenant record, legal info, brand settings | `companies` | Active (missing tagline/banner/media fields) |
| `com/hyrrapp/modules/company/entity/CompanyMember.java` | Entity | Multi-tenant organization membership & work profile | `company_members` | Active |
| `com/hyrrapp/modules/company/entity/CompanyRole.java` | Enum | Organization scoped role enumeration | `company_members.role` | Active |
| `com/hyrrapp/modules/company/entity/CompanyMemberStatus.java` | Enum | Membership lifecycle status | `company_members.status` | Active |
| `com/hyrrapp/modules/company/entity/CompanyInvitation.java` | Entity | Pending / accepted team invitations | `company_invitations` | Active |
| `com/hyrrapp/modules/company/entity/CompanyOwnershipTransfer.java` | Entity | Ownership transfer workflow | `company_ownership_transfers` | Active |
| `com/hyrrapp/modules/user/controller/ProfileController.java` | Controller | Personal candidate profile CRUD and public view | N/A | Active (contains privacy leak) |
| `com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java` | Service | Profile retrieval, section mapping, notifications | Repositories | Active (does not filter on privacy flag) |
| `com/hyrrapp/modules/company/controller/CompanyManagementController.java` | Controller | Company owner profile, team management, company profile CRUD | Repositories | Active (drops update fields) |
| `com/hyrrapp/modules/company/controller/CompanyViewController.java` | Controller | Public company profile discovery and similar companies | Repositories | Active (returns synthetic data) |
| `com/hyrrapp/modules/company/service/impl/CompanyTeamServiceImpl.java` | Service | Team member lifecycle, permissions, owner profile | Repositories | Active (hardcoded fallback defaults) |
| `com/hyrrapp/modules/company/service/impl/CompanyAccessPolicyServiceImpl.java` | Service | Central company membership evaluation | Repositories | Active (arbitrary first-membership lookup) |

---

## 2. CONTROLLERS TO ENDPOINTS MAPPING

| Controller | HTTP Method | Endpoint Path | Auth Requirement | Request DTO | Response DTO | Behavior / Security Status |
|---|---|---|---|---|---|---|
| `ProfileController` | `GET` | `/api/profile` | Authenticated | None | `FullProfileResponse` | Retrieves caller's complete profile. Verified. |
| `ProfileController` | `GET` | `/api/profile/view/{userId}` | Authenticated | None | `FullProfileResponse` | **CRITICAL DEFECT:** Exposes full PII regardless of privacy settings. |
| `ProfileController` | `PUT` | `/api/profile/header-intro` | Authenticated | `HeaderIntroRequest` | `FullProfileResponse` | Updates headline, names, location in `User` & `UserProfile`. |
| `ProfileController` | `PUT` | `/api/profile/about` | Authenticated | `AboutRequest` | `FullProfileResponse` | Updates about summary in `UserProfile`. |
| `ProfileController` | `PUT` | `/api/profile/contact-info` | Authenticated | `ContactInfoRequest` | `FullProfileResponse` | Updates phone, birthday, IM, website. |
| `ProfileController` | `PUT` | `/api/profile/preferences` | Authenticated | `PreferencesRequest` | `FullProfileResponse` | Updates `publicVisibility`, `shareUpdates`, `recruiterSignal`. |
| `ProfileController` | `PUT` | `/api/profile/custom-url` | Authenticated | `CustomUrlRequest` | `FullProfileResponse` | Updates custom URL vanity slug. |
| `ProfileController` | `PUT` | `/api/profile/causes` | Authenticated | `CausesRequest` | `FullProfileResponse` | Replaces causes list in `UserCause`. |
| `ProfileController` | `PUT/POST` | `/api/profile/photo` | Authenticated | `PhotoRequest` | `FullProfileResponse` | Updates profile avatar URL. |
| `ProfileController` | `DELETE` | `/api/profile/photo` | Authenticated | None | `FullProfileResponse` | Removes profile avatar URL. |
| `ProfileController` | `PUT/POST` | `/api/profile/cover-photo` | Authenticated | `CoverPhotoRequest` | `FullProfileResponse` | Updates profile banner URL. |
| `ProfileController` | `DELETE` | `/api/profile/cover-photo` | Authenticated | None | `FullProfileResponse` | Removes profile banner URL. |
| `ProfileController` | `POST` | `/api/profile/experiences` | Authenticated | `ExperienceDTO` | `ExperienceDTO` | Inserts or updates experience item. |
| `ProfileController` | `DELETE` | `/api/profile/experiences/{id}` | Authenticated | None | `Void` | Deletes experience item. |
| `ProfileController` | `POST` | `/api/profile/educations` | Authenticated | `EducationDTO` | `EducationDTO` | Inserts or updates education item. |
| `ProfileController` | `DELETE` | `/api/profile/educations/{id}` | Authenticated | None | `Void` | Deletes education item. |
| `ProfileController` | `POST` | `/api/profile/certifications` | Authenticated | `CertificationDTO` | `CertificationDTO` | Inserts or updates certification item. |
| `ProfileController` | `DELETE` | `/api/profile/certifications/{id}` | Authenticated | None | `Void` | Deletes certification item. |
| `ProfileController` | `POST` | `/api/profile/projects` | Authenticated | `ProjectDTO` | `ProjectDTO` | Inserts or updates portfolio project. |
| `ProfileController` | `DELETE` | `/api/profile/projects/{id}` | Authenticated | None | `Void` | Deletes project item. |
| `ProfileController` | `POST` | `/api/profile/skills` | Authenticated | `SkillDTO` | `SkillDTO` | Associates skill with user. |
| `ProfileController` | `DELETE` | `/api/profile/skills/{id}` | Authenticated | None | `Void` | Removes skill association. |
| `CompanyManagementController` | `GET` | `/api/company/owner-profile` | Authenticated | None | `CompanyOwnerProfileResponse` | Retrieves owner work profile; uses hardcoded defaults. |
| `CompanyManagementController` | `PUT` | `/api/company/owner-profile` | Authenticated | `UpdateCompanyOwnerProfileRequest` | `CompanyOwnerProfileResponse` | Updates owner personal & work profile. |
| `CompanyManagementController` | `GET` | `/api/company/my-memberships` | Authenticated | None | `List<TeamMemberResponse>` | Lists active company memberships for caller. |
| `CompanyManagementController` | `GET` | `/api/company/{companyId}/profile` | Authenticated (Membership enforced) | None | `CompanyProfileResponse` | Retrieves organization profile. |
| `CompanyManagementController` | `PUT` | `/api/company/{companyId}/profile` | `COMPANY_OWNER`, `COMPANY_ADMIN` | `UpdateCompanyProfileRequest` | `CompanyProfileResponse` | **DEFECT:** Drops legal name, tagline, founded year, address, etc. |
| `CompanyManagementController` | `GET` | `/api/company/{companyId}/team` | Company roles | Filter Params | `List<TeamMemberResponse>` | Lists members with filters. |
| `CompanyManagementController` | `PUT` | `/api/company/{companyId}/team/{memberId}` | `COMPANY_OWNER`, `COMPANY_ADMIN` | `UpdateMemberRoleRequest` | `TeamMemberResponse` | Updates member role in company. |
| `CompanyManagementController` | `DELETE` | `/api/company/{companyId}/team/{memberId}` | `COMPANY_OWNER`, `COMPANY_ADMIN` | None | `Void` | Moves member to deleted pool. |
| `CompanyManagementController` | `POST` | `/api/company/{companyId}/team/{memberId}/restore` | `COMPANY_OWNER`, `COMPANY_ADMIN` | None | `TeamMemberResponse` | Restores soft-deleted member. |
| `CompanyManagementController` | `DELETE` | `/api/company/{companyId}/team/{memberId}/permanent` | `COMPANY_OWNER`, `COMPANY_ADMIN` | None | `Void` | Hard-purges member record. |
| `CompanyViewController` | `GET` | `/api/companies/public/{companyId}` | Authenticated (`SecurityConfig`) | None | `CompanyProfileResponse` | **DEFECT:** Returns synthesized "Google" if not found. |
| `CompanyViewController` | `GET` | `/api/companies/public/name/{companyName}` | Authenticated (`SecurityConfig`) | None | `CompanyProfileResponse` | Returns company by name or fallback. |
| `CompanyViewController` | `GET` | `/api/companies/public/search` | Authenticated (`SecurityConfig`) | `query` | `List<CompanyProfileResponse>` | Returns search or 4 hardcoded companies. |
| `CompanyViewController` | `GET` | `/api/companies/public/similar` | Authenticated (`SecurityConfig`) | None | `List<CompanyProfileResponse>` | Returns hardcoded similar companies. |

---

## 3. DTO TO CONTRACT MAPPING

| DTO Class | Direction | Fields Handled | Validation Rules | Persistence Destination |
|---|---|---|---|---|
| `FullProfileResponse` | Response | `userId`, `email`, `fullName`, `headline`, `phone`, `birthday`, 14 section arrays | None | Derived from `User`, `UserProfile`, and child repositories |
| `HeaderIntroRequest` | Request | `firstName`, `lastName`, `additionalName`, `pronouns`, `headline`, `currentPosition`, `industry`, `country`, `state`, `city` | `@NotBlank` on names | Persisted to `UserProfile` and `User` |
| `AboutRequest` | Request | `aboutSummary` | None | Persisted to `UserProfile.aboutSummary` |
| `ContactInfoRequest` | Request | `phone`, `phoneType`, `websiteUrl`, `websiteType`, `instantMessaging`, `birthdayMonth`, `birthdayDay` | None | Persisted to `UserProfile` |
| `PreferencesRequest` | Request | `publicVisibility`, `shareUpdates`, `recruiterSignal` | None | Persisted to `UserProfile` |
| `CustomUrlRequest` | Request | `customUrl` | None | Persisted to `UserProfile.customUrl` |
| `ExperienceDTO` | Bidirectional | `id`, `title`, `employmentType`, `companyName`, `location`, `locationType`, `currentlyWorking`, `startMonth`, `startYear`, `endMonth`, `endYear`, `description`, `skills` | None | Persisted to `UserExperience` |
| `EducationDTO` | Bidirectional | `id`, `school`, `degree`, `fieldOfStudy`, `startYear`, `endYear`, `grade`, `activities`, `description` | None | Persisted to `UserEducation` |
| `CompanyProfileResponse` | Response | `companyId`, `name`, `legalRegisteredName`, `tagline`, `description`, `industry`, `companySize`, `foundedOnFormatted`, `companyType`, `website`, `email`, `phone`, `headquarters`, social URLs, `verificationStatus`, stats | None | Derived from `Company`, repositories, or hardcoded fallbacks |
| `UpdateCompanyProfileRequest` | Request | `name`, `legalRegisteredName`, `tagline`, `description`, `industry`, `companySize`, `foundedYear`, `companyType`, `website`, `email`, `phone`, `address`, `city`, `state`, `country`, social URLs, `logoUrl`, `bannerUrl` | None | Partially persisted to `Company` (**9 fields dropped**) |
| `CompanyOwnerProfileResponse` | Response | `userId`, `name`, `email`, `phone`, `title`, `role`, `department`, `location`, social URLs, `experience`, `bio`, `skills`, emergency contacts, `companyId`, `companyName` | None | Derived from `User`, `CompanyMember`, and hardcoded fallbacks |
| `UpdateCompanyOwnerProfileRequest` | Request | `name`, `email`, `phone`, `title`, `department`, `location`, social URLs, `experience`, `bio`, emergency contacts, `skills` | None | Persisted to `User` and `CompanyMember` |

---

## 4. ENTITIES TO DATABASE TABLES MAPPING

| Entity Class | Table Name | Primary Key | Foreign Keys | Migration Status |
|---|---|---|---|---|
| `User` | `users` | `id` (BIGSERIAL) | None | In `schema.sql` (Line 41) |
| `UserProfile` | `user_profiles` | `id` (BIGSERIAL) | `user_id -> users(id)` (UNIQUE) | Partial in `schema.sql` (Missing 15 columns) |
| `UserExperience` | `user_experiences` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserEducation` | `user_educations` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserCertification` | `user_certifications` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserProject` | `user_projects` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserSkill` | `user_skills` | `id` (BIGSERIAL) | `user_id -> users(id)`, `skill_id -> skills(id)` | In `schema.sql` (Line 629) |
| `Skill` | `skills` | `id` (BIGSERIAL) | None (`uk_skills_name` UNIQUE) | In `schema.sql` (Line 618) |
| `UserVolunteer` | `user_volunteers` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserHonor` | `user_honors` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserPublication` | `user_publications` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserPatent` | `user_patents` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserTestScore` | `user_test_scores` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserCourse` | `user_courses` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserOrganization` | `user_organizations` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserCause` | `user_causes` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserCareerBreak` | `user_career_breaks` | `id` (BIGSERIAL) | `user_id -> users(id)` | **MISSING from `schema.sql`** |
| `UserJobPreference` | `user_job_preferences` | `id` (BIGSERIAL) | `user_id -> users(id)` (UNIQUE) | In `schema.sql` (Line 655) |
| `Company` | `companies` | `id` (BIGSERIAL) | None | In `schema.sql` (Line 233, missing tagline/banner) |
| `CompanyMember` | `company_members` | `id` (BIGSERIAL) | `user_id -> users(id)`, `company_id -> companies(id)` | In `schema.sql` (Line 274) |
| `CompanyInvitation` | `company_invitations` | `id` (BIGSERIAL) | `company_id -> companies(id)`, `invited_by_user_id -> users(id)` | In `schema.sql` (Line 315) |

---

## 5. FRONTEND PAGES TO API MAPPING

| Frontend UI Page | Template File | Script File | API Client File | Target Backend API Route | Working Status |
|---|---|---|---|---|---|
| Candidate Profile Dashboard | `/app/user/profile/user-profile-main/profile-main.html` | `profile-main.js` | `profile-main.api.js` | `GET /api/profile` | Working |
| Candidate Profile Modals (14 modals) | `/app/user/profile/*-modal/*-modal.html` | `*-modal.js` | `*-modal.api.js` | `POST/DELETE /api/profile/*` | Working |
| Public Candidate View | `/app/user/view-profile/view-profile.html` | Embedded script | `/js/core/api-client.js` | `GET /api/profile/view/{userId}` | Working (leaks private PII) |
| Company Owner Profile | `/app/company-owner/profile/profile.html` | `profile.js` | `profile.api.js` | `GET/PUT /api/company/owner-profile` | Working (hardcoded fallbacks) |
| Company Organization Profile | `/app/company-owner/organization/company-profile/company-profile.html` | `company-profile.js` | `company-profile.api.js` | `GET/PUT /api/company/{companyId}/profile` | **DEFECT:** Modal save is DOM-only |
| Public Company View | `/app/user/view-company/view-company.html` | Embedded script | `/js/core/api-client.js` | `GET /api/companies/public/{id}` | Working (displays synthetic Google fallback) |
| Recruiter Workspace Profile | `/app/recruiter/profile/profile.html` | `profile.js` | `profile.api.js` | `GET /api/recruiter/profile` | **BROKEN:** Endpoint does not exist; returns mock |
| Interviewer Workspace Profile | `/app/interviewer/profile/profile.html` | `profile.js` | `profile.api.js` | `GET /api/interviewer/profile` | **BROKEN:** Endpoint does not exist; returns mock |
| Platform Admin Profile | `/app/admin/profile/index.html` | `script.js` | `api.js` | `GET/PUT /api/app/admin/profile` | **BROKEN:** Endpoint does not exist |
| Hiring Manager Profile | **MISSING** | **MISSING** | **MISSING** | `GET /api/hiring-manager/profile` | Missing entirely |
| Super Admin Profile | **MISSING** | **MISSING** | **MISSING** | `GET /api/super-admin/profile` | Missing entirely |

---

## 6. EDITING FORMS TO PERSISTENCE BEHAVIOR

| Form Identifier | Location | Trigger Button | Persistence Call | Resulting DB Update | Defect / Integrity Risk |
|---|---|---|---|---|---|
| Edit Intro Form | Candidate Header | `#btn-edit-intro` | `profileApi.updateHeaderIntro(payload)` | `users`, `user_profiles` | High duplication between tables |
| Edit About Form | Candidate About | `#btn-edit-about` | `profileApi.updateAbout(payload)` | `user_profiles.about_summary` | Functional |
| Experience Modal | Candidate Experience | `#btn-add-experience` | `profileApi.saveExperience(payload)` | `user_experiences` | Table missing in `schema.sql` |
| Education Modal | Candidate Education | `#btn-add-education` | `profileApi.saveEducation(payload)` | `user_educations` | Table missing in `schema.sql` |
| Skills Modal | Candidate Skills | `#btn-add-skill` | `profileApi.saveSkill(payload)` | `user_skills` | Functional |
| Owner Profile Modal | Company Owner | `#co-btn-save-profile` | `profileApi.updateProfile(payload)` | `users`, `company_members` | Arbitrary first owner record selected |
| Organization Header Save | Company Profile | `#co-btn-save-profile` | None (Toast only) | None | **STUBBED:** Toast shown; no data sent |
| Organization Modals (About, Info, Basic, Careers, Social, Media) | Company Profile | `#co-btn-save-edit-modal` | None (DOM textContent update only) | None | **DEFECT:** Edits lost on page refresh |
| Recruiter Profile Form | Recruiter Profile | N/A (Read-only UI) | None | None | Read-only with fake fallback data |
| Interviewer Profile Form | Interviewer Profile | `#btn-save-profile` | `apiClient.request('/api/interviewer/profile')` | None | Endpoint missing on backend (404) |

---

## 7. PERMISSIONS TO PROTECTED OPERATIONS

| Protected Operation | Enforced Via | Allowed Global Roles | Allowed Company Roles | Tenant Isolation Check |
|---|---|---|---|---|
| View own profile | `SecurityConfig` (`authenticated()`) | Any authenticated user | Any | Caller's username / ID |
| View third-party profile | `ProfileController` | Any authenticated user | Any | **None:** Privacy flag ignored |
| Edit personal profile | `ProfileController` | Caller identity | N/A | Caller's username / ID |
| View owner profile | `CompanyManagementController` | Any authenticated user | `COMPANY_OWNER` | Evaluated in service (`findFirst()`) |
| View company private profile | `accessPolicyService.enforceCompanyMembership` | `ADMIN`, `SUPER_ADMIN` | Active member of company | Verified against `company_members` |
| Edit company profile | Method `@PreAuthorize` & access policy | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Verified against `company_members` |
| Upload company documents | Method `@PreAuthorize` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Scoped by company ID |
| Manage company team members | Method `@PreAuthorize` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Verified against `company_members` |
| Initiate ownership transfer | `CompanyOwnershipTransferService` | `COMPANY_OWNER` | `COMPANY_OWNER` | Must be current active owner |
| Access recruiter workspace | `SecurityConfig.requestMatchers("/api/recruiter/**")` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER` | **Conflict:** Must have global role | Global role checked, not tenant role |

---

## 8. TESTS TO FEATURES MAPPING

| Test Class | Test Target | Feature Covered | Execution Status | Defect / Limitation |
|---|---|---|---|---|
| `ProfileCompletionServiceTest` | `ProfileCompletionService` | Profile completion score calculation | **PASSED** (2 tests) | Unit test with mocked repositories |
| `UserProfileFollowIntegrationTest` | `ProfileController` + Follow | Follow eligibility on profile view | Needs DB verification | Only tests follow flag, not section privacy |
| `UserControllerIntegrationTest` | `UserController` | Account basic info CRUD | Needs DB verification | Does not test `UserProfile` or child records |
| `AdminUserControllerIntegrationTest` | `AdminUserController` | Admin user moderation | Needs DB verification | Scoped to platform admin |
| `CompanyRoleAuthorizationTest` | `CompanyAccessPolicyService` | Role checks on company resources | Needs DB verification | Tests permission evaluator |
| `CompanyOwnershipTransferAuthorizationTest` | `CompanyOwnershipTransferService` | Ownership transfer rules | Needs DB verification | Tests transfer lifecycle |
| `CompanyProfileFollowIntegrationTest` | `CompanyViewController` + Follow | Follow eligibility on company view | Needs DB verification | Does not test synthetic Google fallback |
| *Missing Test Classes* | `ProfileController` | Personal section CRUD & Privacy | **NOT IMPLEMENTED** | Zero tests for experience/education CRUD |
| *Missing Test Classes* | `CompanyManagementController` | Company profile update persistence | **NOT IMPLEMENTED** | Zero tests for dropped update fields |
