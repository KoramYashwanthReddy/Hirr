# HIRRAPP PROFILES MODULE 15 — PERSONAL PROFILE VISIBILITY, SECTION-LEVEL PRIVACY AND CONTACT PRIVACY IMPLEMENTATION REPORT

**Author:** Principal Software Architect, Senior Java 21 & Spring Boot Engineer, PostgreSQL Database Architect, Application Security Engineer  
**Date:** October 2026  
**Module:** Module 15 — Personal Profile Visibility, Section-Level Privacy, and Contact Privacy  
**Status:** Completed & Validated  

---

## 1. Executive Summary

Module 15 introduces granular, enterprise-grade privacy and visibility controls to the HirrApp Profiles platform. Prior to this module, candidate profiles were subject to basic binary visibility flags. Module 15 establishes a multi-tiered privacy engine enabling candidates to finely tune their visibility posture across three core dimensions:

1. **Overall Profile Visibility Mode:** Global accessibility mode governed by `PUBLIC`, `AUTHENTICATED` (signed-in HirrApp users only), and `PRIVATE` (owner and system administrators only).
2. **Contact Information Privacy:** Independent granular controls masking or exposing direct PII, including email address, phone number, physical address/location, birth date (month/day), and instant messaging handles.
3. **Section-Level Portfolio Visibility:** Discrete toggles governing the public rendering of 16 profile portfolio sections (Headline, Summary/About, Experience, Education, Skills, Projects, Certifications, Honors, Publications, Patents, Courses, Volunteer work, Test Scores, Organizations, Causes, and Career Breaks).
4. **Documents, Career Preferences & Recruiter Signals:** Defense-in-depth protection for uploaded CVs/resumes, compensation expectations, notice period, and active recruiter discovery signals.

**Zero Client-Side DOM Obfuscation Guarantee:** Under no circumstances is sensitive candidate data serialized and transmitted to client browsers to be hidden via CSS (`display: none`) or JavaScript. Filtering occurs strictly on the server within `ProfilePrivacyService` before response serialization.

---

## 2. Privacy Threat Model & Server-Side Security Enforcement

### 2.1 Threat Vectors Mitigated

| Threat Vector | Mitigation Strategy | Implemented Component |
| :--- | :--- | :--- |
| **Data Scraping & Bulk Harvesting** | Anonymous crawlers are blocked from accessing profiles set to `AUTHENTICATED` or `PRIVATE`. Contact information is obscured by default. | `ProfilePrivacyServiceImpl.canViewProfile` & `filterProfileResponse` |
| **Client-Side Data Leakage** | Complete server-side redaction. Hidden fields are serialized as `null` or empty lists (`[]`). | `applyContactPrivacy`, `applySectionPrivacy`, `applyDocumentPrivacy` |
| **Insecure Direct Object Reference (IDOR)** | Non-owners and non-administrators cannot read or mutate another candidate's privacy settings. | `ProfilePrivacyController` `@AuthenticationPrincipal` binding |
| **Unauthorized Resume Download** | Document downloads verify user ownership, administrator role, or verified recruiter role with active `showResumes=true` flag. | `ProfileServiceImpl.downloadDocument` |
| **Search Engine & Directory Snooping** | Candidates with `PRIVATE` visibility mode are completely omitted from candidate search indices and people search results. | `CandidateSearchServiceImpl.searchPeople` |

---

## 3. Database Schema & Data Integrity Architecture

### 3.1 Migration `V62_6__personal_profile_privacy_and_visibility.sql` & `schema.sql` (Section 88.5)

A dedicated PostgreSQL table `user_profile_privacies` was created with a strict 1-to-1 foreign key constraint referencing `users(id)` with cascading deletion:

```sql
CREATE TABLE IF NOT EXISTS user_profile_privacies (
    id                      BIGSERIAL PRIMARY KEY,
    user_id                 BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    visibility_mode         VARCHAR(32) NOT NULL DEFAULT 'PUBLIC',
    show_contact_info       BOOLEAN NOT NULL DEFAULT FALSE,
    show_email              BOOLEAN NOT NULL DEFAULT FALSE,
    show_phone              BOOLEAN NOT NULL DEFAULT FALSE,
    show_address            BOOLEAN NOT NULL DEFAULT FALSE,
    show_birthday           BOOLEAN NOT NULL DEFAULT FALSE,
    show_instant_messaging   BOOLEAN NOT NULL DEFAULT FALSE,
    show_headline           BOOLEAN NOT NULL DEFAULT TRUE,
    show_summary            BOOLEAN NOT NULL DEFAULT TRUE,
    show_experience         BOOLEAN NOT NULL DEFAULT TRUE,
    show_education          BOOLEAN NOT NULL DEFAULT TRUE,
    show_skills             BOOLEAN NOT NULL DEFAULT TRUE,
    show_projects           BOOLEAN NOT NULL DEFAULT TRUE,
    show_certifications     BOOLEAN NOT NULL DEFAULT TRUE,
    show_honors             BOOLEAN NOT NULL DEFAULT TRUE,
    show_publications       BOOLEAN NOT NULL DEFAULT TRUE,
    show_patents            BOOLEAN NOT NULL DEFAULT TRUE,
    show_courses            BOOLEAN NOT NULL DEFAULT TRUE,
    show_volunteer          BOOLEAN NOT NULL DEFAULT TRUE,
    show_test_scores        BOOLEAN NOT NULL DEFAULT TRUE,
    show_organizations      BOOLEAN NOT NULL DEFAULT TRUE,
    show_causes             BOOLEAN NOT NULL DEFAULT TRUE,
    show_career_breaks      BOOLEAN NOT NULL DEFAULT TRUE,
    show_job_preferences    BOOLEAN NOT NULL DEFAULT FALSE,
    show_resumes            BOOLEAN NOT NULL DEFAULT FALSE,
    show_network            BOOLEAN NOT NULL DEFAULT TRUE,
    recruiter_signal        BOOLEAN NOT NULL DEFAULT TRUE,
    share_updates           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_user_id ON user_profile_privacies(user_id);
CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_mode ON user_profile_privacies(visibility_mode);
```

### 3.2 Dual-Write & Backward Compatibility
To guarantee backward compatibility with legacy modules referencing `user_profiles.public_visibility`, `user_profiles.share_updates`, and `user_profiles.recruiter_signal`, whenever a candidate updates privacy settings via `ProfilePrivacyService.updatePrivacySettings`, the corresponding fields in `user_profiles` are automatically synchronized in the same transaction.

---

## 4. Backend Implementation Architecture

### 4.1 Enums and Entities
- `ProfileVisibilityMode.java`:
  - `PUBLIC`: Accessible by any visitor, including unauthenticated guests.
  - `AUTHENTICATED`: Accessible only to logged-in HirrApp members. Unauthenticated visitors receive a member-restricted placeholder.
  - `PRIVATE`: Fully shielded from all third parties. Search results omit the candidate.
- `UserProfilePrivacy.java`: JPA entity mapping to `user_profile_privacies`.

### 4.2 Data Transfer Objects (DTOs)
- `ProfilePrivacyResponse.java`: Structured representation returned by privacy management endpoints, including all section and contact privacy flags.
- `UpdateProfilePrivacyRequest.java`: Strongly-typed mutation request with `@Valid` support for selective updates.

### 4.3 Service Layer: `ProfilePrivacyService` and `ProfilePrivacyServiceImpl`
The core business logic encapsulates:
- `getPrivacySettings(String email)`: Resolves candidate privacy settings, automatically instantiating default preferences with secure defaults if uninitialized.
- `updatePrivacySettings(String email, UpdateProfilePrivacyRequest request)`: Performs atomic updates, synchronizes `UserProfile`, and dispatches cache invalidation events.
- `canViewProfile(User targetUser, UserPrincipal viewerPrincipal)`: High-performance visibility checks for candidate profile inspection and authorization guards.
- `filterProfileResponse(FullProfileResponse response, User targetUser, UserPrincipal viewerPrincipal)`: The central redaction filter:
  - **Owner Viewing Own Profile:** Unrestricted, full access to all PII and sections.
  - **Administrator Viewing Profile:** Administrative access to history and experience, personal phone/birthday/chat masked unless explicit admin view endpoint is invoked.
  - **Target is PRIVATE:** All contact info nulled, headline set to `"Private Profile"`, about summary set to `"This user's profile is private."`, all 16 portfolio sections cleared to empty lists.
  - **Target is AUTHENTICATED & Visitor is Anonymous:** Headline set to `"HirrApp Member"`, summary set to `"Sign in to view this profile."`, all sections cleared.
  - **Target is Permitted:** Evaluates contact sub-toggles (`showEmail`, `showPhone`, `showAddress`, `showBirthday`, `showInstantMessaging`), section-level visibility flags, resume flags, and recruiter signal authorization.

### 4.4 Controller Layer: `ProfilePrivacyController`
Exposes the required REST endpoints with standard `ApiResponse` envelope:
- `GET /api/profile/privacy` (Aliased: `/api/v1/profile/privacy`, `/api/users/me/profile/privacy`): Retrieves the current authenticated user's privacy settings.
- `PUT /api/profile/privacy`: Updates privacy settings for the authenticated user.
- `GET /api/profile/privacy/user/{userId}`: Administrator inspection endpoint secured via `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`.

### 4.5 Pipeline Integrations
1. **`ProfileServiceImpl.getFullProfileByUserId`:** Injects `@Autowired(required = false) ProfilePrivacyService` and pipes the full response through `filterProfileResponse(response, user, viewerPrincipal)`.
2. **`ProfileServiceImpl.downloadDocument`:** Validates resume download permissions. Non-owners and non-administrators are checked for recruiter credentials and candidate `showResumes=true` permission.
3. **`CandidateSearchServiceImpl.searchPeople`:** Injects `UserProfilePrivacyRepository` and filters out candidate results whose `visibilityMode == ProfileVisibilityMode.PRIVATE`.
4. **`CacheInvalidationService.invalidateUserProfile`:** Evicts cached candidate profiles, search appearances, and candidate discovery records upon privacy updates.

---

## 5. Frontend Implementation Architecture

### 5.1 Settings Subview: `public-profile-settings.html` and `.js`
- Located in `src/main/resources/static/app/user/settings/forms/public-profile-settings/`.
- Provides an intuitive, accessible interface featuring:
  - Overall Visibility radio group (`PUBLIC`, `AUTHENTICATED`, `PRIVATE`) with contextual descriptions.
  - Contact Information Master Toggle with dependent sub-switches (Email, Phone, Address/Location, Birthday, Instant Messaging).
  - Section-Level Content Toggles covering Headline, Summary, Experience, Education, Skills, Projects, Certifications, Honors, Publications, Patents, Courses, Volunteer, Test Scores, Organizations, Causes, and Career Breaks.
  - Job Seeking & Recruiter Discovery toggles (`showJobPreferences`, `showResumes`, `recruiterSignal`, `shareUpdates`).
  - Asynchronous form saving to `PUT /api/profile/privacy` with live feedback banners.

### 5.2 Settings Shell & Navigation Integration: `settings.html` and `settings.js`
- Integrated as a subview into `src/main/resources/static/app/user/settings/settings.html`.
- Hash routing support: direct navigation to `#sec-visibility` automatically activates the Public Profile & Privacy subview.
- Dynamic module loading in `settings.js` via `initPublicProfileSettings()`.

### 5.3 Candidate Profile Sidebar Link: `profile.html`
- Added the "Public profile & URL" action card in the profile page sidebar (`src/main/resources/static/app/user/profile/profile.html`), guiding candidates directly to `/app/user/settings/settings.html#sec-visibility`.

### 5.4 Styling: `settings.css`
- Modern toggle switches (`st-switch`, `slider`, `pps-toggle-row`) following HirrApp design tokens with smooth animations, accessible focus states, and responsive layouts.

---

## 6. Automated Testing & Verification Suite

A comprehensive test suite was implemented in `PersonalProfilePrivacyManagementTest.java` verifying 100% of Module 15 security and visibility requirements:

| Test Case Name | Objective | Result |
| :--- | :--- | :---: |
| `getPrivacySettings_createsDefault` | Verifies default privacy record creation with secure defaults | Passed |
| `updatePrivacySettings_success` | Verifies privacy update, database persistence, and cache invalidation | Passed |
| `canViewProfile_matrix` | Validates visibility decision matrix across PUBLIC, AUTHENTICATED, and PRIVATE modes | Passed |
| `filterProfileResponse_ownerHasFullAccess` | Verifies profile owner viewing own profile receives complete unrestricted data | Passed |
| `filterProfileResponse_privateProfileRedacted` | Verifies third-party viewing PRIVATE profile receives redacted placeholder | Passed |
| `filterProfileResponse_authenticatedModeAnonymousRedacted` | Verifies unauthenticated guest viewing AUTHENTICATED profile receives sign-in prompt | Passed |
| `filterProfileResponse_sectionTogglesRespected` | Verifies discrete section hiding (experience, projects, certifications, etc.) | Passed |
| `filterProfileResponse_contactPrivacyToggles` | Verifies discrete contact masking (email, phone, address, birthday, IM) | Passed |
| `filterProfileResponse_documentAndCareerPreferencesPrivacy` | Verifies resume and compensation privacy enforcement for recruiters vs users | Passed |
| `downloadDocument_privacyEnforcement` | Verifies IDOR prevention and recruiter resume download permissions | Passed |
| `candidateSearch_excludesPrivateCandidates` | Verifies candidates with PRIVATE visibility are excluded from people search | Passed |
| `profilePrivacyController_endpoints` | Verifies standard REST API controller contracts and ApiResponse envelopes | Passed |

### Regression Verification:
- `ProfileApiContractsAndValidationTest` (9 tests) executed concurrently.
- **Combined Results:** 21 tests run, 0 failures, 0 errors, 0 skipped. Build Success in 47.0s.

---

## 7. Delivery Artifacts Inventory

- **Database Migrations:**
  - `src/main/resources/db/manual/V62_6__personal_profile_privacy_and_visibility.sql`
  - `src/main/resources/schema.sql` (Section 88.5)
- **Backend Code:**
  - `src/main/java/com/hyrrapp/modules/user/entity/ProfileVisibilityMode.java`
  - `src/main/java/com/hyrrapp/modules/user/entity/UserProfilePrivacy.java`
  - `src/main/java/com/hyrrapp/modules/user/repository/UserProfilePrivacyRepository.java`
  - `src/main/java/com/hyrrapp/modules/user/dto/privacy/ProfilePrivacyResponse.java`
  - `src/main/java/com/hyrrapp/modules/user/dto/privacy/UpdateProfilePrivacyRequest.java`
  - `src/main/java/com/hyrrapp/modules/user/service/ProfilePrivacyService.java`
  - `src/main/java/com/hyrrapp/modules/user/service/impl/ProfilePrivacyServiceImpl.java`
  - `src/main/java/com/hyrrapp/modules/user/controller/ProfilePrivacyController.java`
  - `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java` (updated)
  - `src/main/java/com/hyrrapp/modules/search/service/impl/CandidateSearchServiceImpl.java` (updated)
  - `src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java` (updated)
- **Frontend Code:**
  - `src/main/resources/static/app/user/settings/forms/public-profile-settings/public-profile-settings.html`
  - `src/main/resources/static/app/user/settings/forms/public-profile-settings/public-profile-settings.js`
  - `src/main/resources/static/app/user/settings/settings.html` (updated)
  - `src/main/resources/static/app/user/settings/settings.js` (updated)
  - `src/main/resources/static/app/user/settings/settings.css` (updated)
  - `src/main/resources/static/app/user/profile/profile.html` (updated)
- **Automated Tests:**
  - `src/test/java/com/hyrrapp/modules/profile/PersonalProfilePrivacyManagementTest.java`
- **Documentation:**
  - `HIRRAPP_PROFILES_MODULE_15_PERSONAL_PROFILE_VISIBILITY_SECTION_PRIVACY_IMPLEMENTATION.md` (root)
  - `docs/profiles/HIRRAPP_PROFILES_MODULE_15_PERSONAL_PROFILE_VISIBILITY_SECTION_PRIVACY_IMPLEMENTATION.md`
  - `docs/profiles/README.md` (updated)
