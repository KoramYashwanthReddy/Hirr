# HIRRAPP — MODULE 07: SKILLS, PROJECTS, CERTIFICATIONS, ACHIEVEMENTS AND PORTFOLIO MANAGEMENT

**Module Name:** Skills, Projects, Certifications, Achievements and Portfolio Management  
**Module ID:** HirrApp Profiles Roadmap — Module 07 of 28  
**Status:** `COMPLETE`  
**Date:** October 19, 2026  
**Architect/Engineer:** Senior Java 21, Spring Boot, PostgreSQL, Application Security & QA Engineer  

---

## 1. Executive Summary

Module 07 of the HirrApp Profiles Platform establishes a complete, robust, and secure professional profile-content management system for user skills, personal/professional projects, licenses & certifications, achievements (honors & awards, publications, patents, test scores), and portfolio links.

All operations are backed by persistent PostgreSQL storage (`user_skills`, `skills`, `user_projects`, `user_certifications`, `user_honors`, `user_publications`, `user_patents`, `user_test_scores`, `user_profiles`), ensuring zero mock/fake data or localStorage dependence. Furthermore, rigorous IDOR access controls, safe URL scheme validation (blocking `javascript:`, `data:`, `file:`, `vbscript:` to prevent XSS and SSRF), date range validations, duplicate skill protection, and privacy redacting on public profiles have been implemented and verified.

The full Profiles Platform regression test suite (Modules 02 to 07) passes with **64/64 tests green**.

---

## 2. Initial Codebase Findings

1. **Entities & PostgreSQL Schemas**:
   - `UserSkill` (`user_skills`): Stores canonical user skills with columns `is_primary`, `proficiency_level`, `years_of_experience`, `verified_status`, and unique constraint `uk_user_skills_user_skill` on `(user_id, skill_id)`.
   - `Skill` (`skills`): Global normalized skills taxonomy catalog with `name` and `category`.
   - `UserProject` (`user_projects`): Models projects with `name`, `currently_working`, `start_month`, `start_year`, `end_month`, `end_year`, `associated_with`, `project_url`, `description`, and `skills`.
   - `UserCertification` (`user_certifications`): Models certifications with `name`, `issuing_organization`, `issue_month`, `issue_year`, `expiration_month`, `expiration_year`, `credential_id`, and `credential_url`.
   - Achievements: `UserHonor` (`user_honors`), `UserPublication` (`user_publications`), `UserPatent` (`user_patents`), `UserTestScore` (`user_test_scores`).
   - Portfolio & External Links: Stored directly in `user_profiles` (`website_url`, `website_type`, `custom_url`), as well as dedicated project URLs and publication URLs.

2. **Previous Gaps Identified in Module 07 Scope**:
   - `ProfileController` and `ProfileService` previously only exposed `POST` and `DELETE` endpoints for these sub-resources, lacking RESTful `GET` (list and by ID) and `PUT` endpoints.
   - Deletion and update operations in `ProfileServiceImpl` previously lacked IDOR checks (calling repository `deleteById` directly without verifying whether the record belongs to the authenticated user).
   - Missing URL scheme validation on user-submitted URLs (`projectUrl`, `credentialUrl`, `publicationUrl`, `patentUrl`), creating potential XSS and SSRF vectors.
   - Missing date range validations (e.g. allowing project `startYear > endYear` or certification `issueYear > expirationYear`).
   - `SkillDTO` in `FullProfileResponse.java` lacked canonical proficiency level, years of experience, primary flag, and verified status fields.

---

## 3. Existing Functionality Reused

1. **JPA Repositories**: Reused `UserSkillRepository`, `SkillRepository`, `UserProjectRepository`, `UserCertificationRepository`, `UserHonorRepository`, `UserPublicationRepository`, `UserPatentRepository`, `UserTestScoreRepository`, and `UserProfileRepository`.
2. **DTO Contracts**: Reused and enriched `FullProfileResponse` inner DTOs (`SkillDTO`, `ProjectDTO`, `CertificationDTO`, `HonorDTO`, `PublicationDTO`, `PatentDTO`, `TestScoreDTO`).
3. **Notification Bus**: Reused `NotificationService` to automatically trigger `GENERAL` notification alerts whenever candidate profile sections are updated.
4. **Network & Identity**: Preserved `ProfileIdentityService` and public profile viewer privacy filters established in Modules 03 and 04.
5. **Frontend API Client**: Reused `/js/core/api-client.js` with session authentication headers and token refresh.

---

## 4. Files Created

1. `src/test/java/com/hyrrapp/modules/profile/ProfessionalSkillsProjectsCertificationsAchievementsTest.java`: Comprehensive automated test suite containing 16 unit tests covering:
   - Skills CRUD, blank validation, IDOR update prevention, IDOR delete prevention.
   - Projects CRUD, date range validation (`startYear <= endYear`), unsafe URL rejection (`javascript:`, `data:`, `file:`), IDOR prevention.
   - Certifications CRUD, date range validation (`issueYear <= expirationYear`), unsafe URL rejection, IDOR prevention.
   - Publications and honors CRUD, URL validation, and IDOR prevention.
2. `HIRRAPP_PROFILES_MODULE_07_SKILLS_PROJECTS_CERTIFICATIONS_ACHIEVEMENTS_PORTFOLIO.md`: This comprehensive verification report.

---

## 5. Files Modified

1. [FullProfileResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/dto/profile/FullProfileResponse.java):
   - Added canonical fields to `SkillDTO`: `Boolean primary`, `String proficiencyLevel`, `Double yearsOfExperience`, `String verifiedStatus`.
2. [ProfileService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/ProfileService.java):
   - Added signatures for `getCertifications`, `getCertificationById`, `getProjects`, `getProjectById`, `getSkills`, `getSkillById`, `getHonors`, `getHonorById`, `getPublications`, `getPublicationById`, `getPatents`, `getPatentById`, `getTestScores`, `getTestScoreById`.
3. [ProfileServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java):
   - Implemented `validateSafeUrl(String url, String fieldName)` rejecting `javascript:`, `data:`, `file:`, `vbscript:`, and non-HTTP/HTTPS schemes.
   - Added IDOR ownership verification across all `save*`, `update*`, `delete*`, and `get*ById` operations for certifications, projects, skills, volunteers, honors, publications, patents, and test scores (`if (!entity.getUser().getId().equals(user.getId())) throw new AccessDeniedException(...)`).
   - Added date range validations for projects and certifications.
   - Added `mapToSkillDTO` with complete metadata mapping.
4. [ProfileController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java):
   - Added RESTful GET (list & by ID), PUT, POST, DELETE endpoints with singular and plural aliases for `/certifications`, `/projects`, `/skills`, `/honors`, `/publications`, `/patents`, `/test-scores`.
5. [profile.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/profile/profile.api.js):
   - Extended frontend API client with complete methods: `getCertifications`, `getCertificationById`, `updateCertification`, `getProjects`, `getProjectById`, `updateProject`, `getSkills`, `getSkillById`, `updateSkill`, `getHonors`, `getHonorById`, `updateHonor`, `getPublications`, `getPublicationById`, `updatePublication`, `getPatents`, `getPatentById`, `updatePatent`, `getTestScores`, `getTestScoreById`, `updateTestScore`.

---

## 6. Database and Migration Changes

No schema modifications were required. The underlying PostgreSQL tables (`user_skills`, `skills`, `user_projects`, `user_certifications`, `user_honors`, `user_publications`, `user_patents`, `user_test_scores`, `user_profiles`) created and audited in Module 04 were verified to be fully aligned with all JPA mappings and constraint definitions:
- Foreign keys to `users(id)` with `ON DELETE CASCADE`.
- Unique constraint `uk_user_skills_user_skill` on `user_skills(user_id, skill_id)`.
- Existing production data preserved without drops or alterations.

---

## 7. Actual Implemented API Endpoints

### 7.1 Skills Management
- `GET /api/profile/skills` (or `/api/profile/skill`) — List authenticated user's skills.
- `GET /api/profile/skills/{id}` — Get single skill by ID with ownership check.
- `POST /api/profile/skills` — Add new skill (checks taxonomy, prevents duplicates).
- `PUT /api/profile/skills/{id}` — Update skill proficiency, experience, or primary flag.
- `DELETE /api/profile/skills/{id}` — Delete skill with IDOR verification.

### 7.2 Projects Management
- `GET /api/profile/projects` (or `/api/profile/project`) — List authenticated user's projects.
- `GET /api/profile/projects/{id}` — Get single project by ID with ownership check.
- `POST /api/profile/projects` — Create project with URL sanitization and date range check.
- `PUT /api/profile/projects/{id}` — Update project with ownership check.
- `DELETE /api/profile/projects/{id}` — Delete project with IDOR verification.

### 7.3 Certifications Management
- `GET /api/profile/certifications` (or `/api/profile/certification`) — List certifications.
- `GET /api/profile/certifications/{id}` — Get single certification by ID.
- `POST /api/profile/certifications` — Create certification with expiration check and URL sanitization.
- `PUT /api/profile/certifications/{id}` — Update certification details.
- `DELETE /api/profile/certifications/{id}` — Delete certification with IDOR verification.

### 7.4 Achievements Management
- `GET /api/profile/honors` & `GET /api/profile/honors/{id}` — Honors & awards.
- `POST /api/profile/honors`, `PUT /api/profile/honors/{id}`, `DELETE /api/profile/honors/{id}`
- `GET /api/profile/publications` & `GET /api/profile/publications/{id}` — Publications.
- `POST /api/profile/publications`, `PUT /api/profile/publications/{id}`, `DELETE /api/profile/publications/{id}`
- `GET /api/profile/patents` & `GET /api/profile/patents/{id}` — Patents.
- `POST /api/profile/patents`, `PUT /api/profile/patents/{id}`, `DELETE /api/profile/patents/{id}`
- `GET /api/profile/test-scores` & `GET /api/profile/test-scores/{id}` — Test scores.
- `POST /api/profile/test-scores`, `PUT /api/profile/test-scores/{id}`, `DELETE /api/profile/test-scores/{id}`

### 7.5 Portfolio Links
- Managed via `UserProfile.websiteUrl`, `websiteType`, `customUrl` through:
  - `PUT /api/profile/contact-info`
  - `PUT /api/profile/custom-url`
  - In addition to project live URLs and publication links with safe URL scheme enforcement.

---

## 8. Security, Ownership and Privacy

1. **IDOR Immunity**:
   Every mutation (`save*`, `update*`, `delete*`) and singular lookup (`get*ById`) verifies `entity.getUser().getId().equals(user.getId())`. Unauthorized access immediately throws `AccessDeniedException` (HTTP 403).
2. **Safe URL Scheme Enforcement**:
   Every URL passed into projects, certifications, publications, and patents is validated by `validateSafeUrl`:
   - Rejects `javascript:`, `data:`, `file:`, `vbscript:`.
   - Requires schemes to start with `http://` or `https://`.
3. **Public Visibility & Privacy**:
   When viewing another user's profile via `GET /api/profile/view/{userId}`, if `publicVisibility == false` and the viewer is neither the owner nor an administrator (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`), all sections (skills, projects, certifications, honors, publications, patents, test scores) are redacted to empty lists and contact info/PII is cleared.

---

## 9. Automated Test Verification Results

### Command Executed:
```powershell
.\mvnw.cmd test "-Dtest=CanonicalProfileDataArchitectureTest,ProfileDatabaseSchemaAndIntegrityTest,ProfileApiContractsAndValidationTest,PersonalProfileAndAccountIdentityTest,ProfessionalExperienceAndEducationTest,ProfessionalSkillsProjectsCertificationsAchievementsTest"
```

### Execution Results:
```text
[INFO] Running Module 02: Canonical Personal Profile, Company Profile, and Membership Data Architecture Tests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 05: Core Personal Profile and Account Identity Management Tests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 06: Professional Experience, Employment History and Education Management Tests
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 07: Skills, Projects, Certifications, Achievements and Portfolio Management Tests
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 03: Profile API Contracts, Validation, and Privacy Regression Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 04: Profile Database Schema, Migrations, Constraints and Data Integrity Tests
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] Results:
[INFO] Tests run: 64, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] BUILD SUCCESS
[INFO] Total time:  29.301 s
```

---

## 10. Known Issues and Limitations

- Advanced automated skill endorsement mechanisms and third-party credential verification APIs (e.g., Credly / Accredible webhooks) are planned for Module 26 (Profile Completion and Recruiter Discovery).

---

## 11. Next Recommended Module

**Module 08 — Resume, CV, Profile Documents and Secure File Management.**
