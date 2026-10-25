# HIRRAPP — PROFILES PLATFORM MODULE 09
## Candidate Career Preferences, Job Preferences, and Recruiter Availability Report

---

### 1. Executive Summary

Module 09 of the HirrApp Profiles Platform implements a robust, privacy-first career and job preference management system integrated with recruiter availability and contact preferences. The module extends the canonical personal profile architecture established in earlier modules (Modules 01–08), enabling candidates to maintain granular target roles, career objectives, employment types, work modes, target locations, relocation willingness, currency-aware compensation expectations, employment timing (notice period, start date), and recruiter availability contact channels.

Persistence is anchored in PostgreSQL using the canonical `user_job_preferences` and `user_career_goals` structures. Access control derives candidate identity strictly from the authenticated security context, protecting against Insecure Direct Object References (IDOR). Public profile views enforce strict privacy redactions by default (masking sensitive compensation, notice period, contact phone, and availability notes for unprivileged viewers), while granting complete access to profile owners and administrators. The frontend forms (`#form-open-work` and `#form-preferences` in `profile.html` / `profile.js`) have been connected to real backend endpoints using the shared API client. All 95 automated profile tests across Modules 02 through 09 pass cleanly.

---

### 2. Initial Codebase Findings

1. **Existing Preference Tables**: Prior to Module 09, `user_job_preferences`, `user_preferred_job_titles`, `user_preferred_work_modes`, `user_preferred_locations`, and `user_career_goals` existed in `schema.sql` and entity mappings, but were only partially populated and lacked structured fields for career objectives, industry categories, seniority, relocation, currency/period compensation ranges, and recruiter contact windows.
2. **DTO & Service Decoupling**: `FullProfileResponse` had an initial stub for preferences, but lacked full serialization for recruiter contact parameters, compensation bounds, and career goals lists.
3. **Frontend Mock Submissions**: In `profile.js`, `#form-open-work` was updating client-side DOM nodes without issuing network requests, while `#form-preferences` was persisting only legacy boolean flags (`publicVisibility`, `shareUpdates`, `recruiterSignal`) while discarding form inputs (`noticePeriod`, `expectedSalary`, `workModes`, `locations`).
4. **Independent Interview & Calendar Systems**: HirrApp already possessed an active interview scheduling and calendar engine (`modules/calendar`); candidate recruiter availability preferences were integrated cleanly as profile contact preferences without interfering with calendar booking infrastructure.

---

### 3. Existing Implementations Reused

* **Database Entities**: Reused and enhanced `UserJobPreference`, `UserCareerGoal`, and their collection tables (`user_preferred_job_titles`, `user_preferred_work_modes`, `user_preferred_locations`, `user_preferred_employment_types`).
* **Repositories**: Reused `UserJobPreferenceRepository` and `UserCareerGoalRepository`.
* **Security & Principal Context**: Reused Spring Security `UserPrincipal` and `ProfileIdentityService` follow/viewer status resolver.
* **Notification System**: Integrated with `NotificationService` to publish profile update notifications upon preference updates.
* **Shared Frontend Utilities**: Reused `/js/core/api-client.js` and `/js/core/storage.js`.

---

### 4. Files Created

1. `src/test/java/com/hyrrapp/modules/profile/CandidateCareerAndJobPreferencesTest.java`: Comprehensive JUnit 5 + Mockito test suite (19 test cases) validating career goals, job preferences, compensation range constraints, timezone validation, IDOR security, and public profile privacy redactions.

---

### 5. Files Modified

1. `src/main/resources/schema.sql`: Added idempotent `ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS ...` migrations for career objective, industry, seniority, relocation, work authorization, compensation period, recruiter availability, contact method, time window, time zone, phone, and availability notes.
2. `src/main/java/com/hyrrapp/modules/user/entity/UserJobPreference.java`: Added new JPA columns, builder defaults, and lifecycle timestamps.
3. `src/main/java/com/hyrrapp/modules/user/dto/profile/FullProfileResponse.java`: Added `JobPreferenceDTO` and `careerGoals` fields with comprehensive inner DTO definitions.
4. `src/main/java/com/hyrrapp/modules/user/dto/profile/ProfileRequests.java`: Added granular preference DTOs (`CareerPreferencesRequest`, `JobCharacteristicsRequest`, `CompensationPreferencesRequest`, `AvailabilityPreferencesRequest`, `RecruiterContactPreferencesRequest`).
5. `src/main/java/com/hyrrapp/modules/user/service/ProfileService.java`: Declared preference and career goal retrieval/update methods.
6. `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`: Injected `jobPreferenceRepository` and `careerGoalRepository`, implemented preference updates, salary/timezone validation, and public profile privacy redaction.
7. `src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java`: Added REST endpoints for `/api/profile/preferences` (`GET`, `PUT`), `/api/profile/preferences/jobs`, `/api/profile/preferences/career`, `/api/profile/preferences/compensation`, `/api/profile/preferences/availability`, `/api/profile/preferences/contact`, and `/api/profile/preferences/goals`.
8. `src/main/resources/static/app/user/profile/profile.api.js`: Added frontend API client functions for all preference endpoints.
9. `src/main/resources/static/app/user/profile/profile.js`: Wired `#form-open-work` and `#form-preferences` submissions and populated preference fields upon profile data load.
10. `src/test/java/com/hyrrapp/modules/profile/ProfileApiContractsAndValidationTest.java`: Updated constructor mocks for `ProfileServiceImpl`.
11. `src/test/java/com/hyrrapp/modules/profile/PersonalProfileAndAccountIdentityTest.java`: Updated constructor mocks for `ProfileServiceImpl`.
12. `src/test/java/com/hyrrapp/modules/profile/ProfessionalExperienceAndEducationTest.java`: Updated constructor mocks for `ProfileServiceImpl`.
13. `src/test/java/com/hyrrapp/modules/profile/ProfessionalSkillsProjectsCertificationsAchievementsTest.java`: Updated constructor mocks for `ProfileServiceImpl`.
14. `src/test/java/com/hyrrapp/modules/profile/ProfileDocumentsAndSecureStorageTest.java`: Updated constructor mocks for `ProfileServiceImpl`.

---

### 6. Database and Migration Changes

The PostgreSQL database schema was enhanced idempotently in `src/main/resources/schema.sql`:

```sql
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS career_objective VARCHAR(500);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS target_industry VARCHAR(100);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS preferred_seniority VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS willing_to_relocate BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS work_authorization VARCHAR(100);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS compensation_period VARCHAR(20) DEFAULT 'ANNUAL';
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS recruiter_availability VARCHAR(50) DEFAULT 'OPEN';
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS preferred_contact_method VARCHAR(50) DEFAULT 'EMAIL';
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS available_time_window VARCHAR(100);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS time_zone VARCHAR(50) DEFAULT 'Asia/Kolkata';
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS availability_notes VARCHAR(500);
```

---

### 7. Preference Data Model

* **Target Roles**: `desiredJobTitles` (`Set<String>`) in `user_preferred_job_titles` join table.
* **Work Modes**: `workModes` (`Set<String>`) in `user_preferred_work_modes` (`REMOTE`, `HYBRID`, `ONSITE`).
* **Locations**: `preferredLocations` (`Set<String>`) in `user_preferred_locations`.
* **Employment Types**: `employmentTypes` (`Set<String>`) in `user_preferred_employment_types` (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`).
* **Compensation**: `salaryMin` (`DECIMAL(15,2)`), `salaryMax` (`DECIMAL(15,2)`), `salaryCurrency` (`VARCHAR(10)`), `compensationPeriod` (`ANNUAL`, `MONTHLY`, `HOURLY`), `preferNotToSpecifySalary` (`BOOLEAN`).
* **Employment Timing**: `noticePeriod` (`VARCHAR(50)`), `startDate` (`VARCHAR(50)`), `visibility` / `jobSearchStatus` (`VARCHAR(50)`).
* **Recruiter Availability**: `recruiterAvailability` (`OPEN`, `BUSY`, `NOT_AVAILABLE`), `preferredContactMethod` (`EMAIL`, `PHONE`), `availableTimeWindow` (`VARCHAR(100)`), `timeZone` (`VARCHAR(50)`), `contactPhone` (`VARCHAR(50)`), `availabilityNotes` (`VARCHAR(500)`).
* **Career Goals**: `user_career_goals` table with `goal` (`VARCHAR(150)`), bound to `user_id`.

---

### 8. Actual REST API Endpoints

All endpoints are mapped under `/api/profile`, `/api/users/me/profile`, and `/api/v1/profile`:

| Method | Endpoint | Request Payload | Response Data | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/profile/preferences` | None | `JobPreferenceDTO` | Retrieve authenticated user's job & recruiter preferences |
| `PUT` | `/api/profile/preferences` | `PreferencesRequest` | `FullProfileResponse` | Consolidated update of user profile and job preferences |
| `GET` | `/api/profile/preferences/career` | None | `JobPreferenceDTO` | Retrieve career goals & target role preferences |
| `PUT` | `/api/profile/preferences/career` | `CareerPreferencesRequest` | `JobPreferenceDTO` | Update target roles, objective, industry, seniority |
| `GET` | `/api/profile/preferences/jobs` | None | `JobPreferenceDTO` | Retrieve preferred employment types, work modes, locations |
| `PUT` | `/api/profile/preferences/jobs` | `JobCharacteristicsRequest` | `JobPreferenceDTO` | Update work modes, locations, relocation, authorization |
| `GET` | `/api/profile/preferences/compensation` | None | `JobPreferenceDTO` | Retrieve compensation expectations |
| `PUT` | `/api/profile/preferences/compensation` | `CompensationPreferencesRequest` | `JobPreferenceDTO` | Update compensation range, currency, period |
| `GET` | `/api/profile/preferences/availability` | None | `JobPreferenceDTO` | Retrieve job search status and notice period |
| `PUT` | `/api/profile/preferences/availability` | `AvailabilityPreferencesRequest` | `JobPreferenceDTO` | Update job search status, notice period, availability |
| `GET` | `/api/profile/preferences/contact` | None | `JobPreferenceDTO` | Retrieve recruiter contact preferences & time window |
| `PUT` | `/api/profile/preferences/contact` | `RecruiterContactPreferencesRequest` | `JobPreferenceDTO` | Update contact method, timezone, phone, availability notes |
| `GET` | `/api/profile/preferences/goals` | None | `List<String>` | Retrieve list of career goals |
| `PUT` | `/api/profile/preferences/goals` | `List<String>` | `List<String>` | Replace list of career goals |

---

### 9. Validation Rules

1. **Compensation Bounds**:
   * Minimum salary cannot be negative (`salaryMin >= 0`).
   * Maximum salary cannot be negative (`salaryMax >= 0`).
   * Minimum salary cannot exceed maximum salary (`salaryMin <= salaryMax`).
2. **Time Zone Validation**:
   * Must parse via standard IANA zone identifier `java.time.ZoneId.of(timeZone)`. Invalid identifiers trigger an immediate `BadRequestException`.
3. **Career Goals**:
   * Filtered for non-empty, trimmed, and deduplicated values.
4. **Ownership & Access**:
   * Security principal derived directly from Spring Security context. Path variables or payload user IDs cannot override caller identity.

---

### 10. Privacy and Authorization Behavior

* **Candidate Ownership (`isSelf`)**: Profile owners always see their complete, unredacted compensation expectations, notice period, contact phone, and availability notes.
* **Administrator Access (`isPrivileged`)**: Users with `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` have administrative visibility into full preferences for candidate support and compliance.
* **Public & External Visitors (`!isSelf && !isPrivileged`)**:
  * Private profiles (`publicVisibility = false`): Preferences object is set to `null` and career goals are cleared.
  * Public profiles (`publicVisibility = true`): Sensitive fields (`salaryMin`, `salaryMax`, `expectedSalary`, `noticePeriod`, `contactPhone`, `availabilityNotes`) are explicitly redacted to `null`. Public visitors can only view non-sensitive preferences (e.g., target job titles, work mode preferences, general locations).

---

### 11. Frontend Integration

1. **Profile Data Loading**: `populateUserInfo()` inspects `user.jobPreferences` to dynamically show/hide `#pf-open-work-card` based on `jobSearchStatus`, populate the `#open-status-title`, `#open-status-badge`, and `#open-target-roles`, and pre-fill form fields in `#modal-preferences`.
2. **Open-to-Work Form (`#form-open-work`)**: Connected to `profileApi.updateAvailabilityPreferences()`. Successfully persists status, notice badge, and availability notes, triggering automatic profile re-fetching.
3. **Preferences Form (`#form-preferences`)**: Connected to `profileApi.updateJobPreferences()`. Persists notice period, compensation, parsed work modes, and preferred locations, confirming success via toast notifications.

---

### 12. Automated Testing & Verification

Executed commands:
```powershell
.\mvnw.cmd test-compile
.\mvnw.cmd test "-Dtest=CandidateCareerAndJobPreferencesTest"
.\mvnw.cmd test "-Dtest=CanonicalProfileAndMembershipArchitectureTest,ProfileApiContractsAndValidationTest,ProfileDatabaseSchemaAndIntegrityTest,PersonalProfileAndAccountIdentityTest,ProfessionalExperienceAndEducationTest,ProfessionalSkillsProjectsCertificationsAchievementsTest,ProfileDocumentsAndSecureStorageTest,CandidateCareerAndJobPreferencesTest"
```

**Actual Test Results**:
* `CandidateCareerAndJobPreferencesTest`: **19 tests run, 0 failures, 0 errors**
* Full Profile Platform Suite (Modules 02–09): **95 tests run, 0 failures, 0 errors**
* Build Status: **BUILD SUCCESS**

---

### 13. Known Limitations & Roadmap Deferrals

* **Section-Level Granular Visibility Configuration**: Complete user-configurable toggles per preference attribute will be unified under Module 15 (Profile Visibility & Privacy Controls).
* **Direct Calendar Booking Integration**: Candidate preference windows serve as advisory contact windows; automated booking slot scheduling belongs to the Calendar/Interview engine.
* **Company Governance & Work Profiles**: Organization-managed profiles and company-scoped preferences are deferred to Modules 10–14.

---

### 14. Manual Verification Instructions

1. Start the backend: `.\mvnw.cmd spring-boot:run`.
2. Authenticate as a user and navigate to `/app/user/profile/profile.html`.
3. Click "Edit Talent & Career Preferences" button to open `#modal-preferences`.
4. Modify Notice Period, Expected CTC, Work Mode, and Preferred Locations, then click "Save Preferences".
5. Confirm toast message appears: `"Profile preferences saved successfully!"`.
6. Reload the page; verify that updated preferences remain persisted in the modal and profile cards.
7. Open `#modal-open-work`, change job search status, and save; verify `#pf-open-work-card` reflects the persisted status.
8. View the profile from an unauthenticated or different user session; confirm salary and contact phone are redacted from network responses.

---

### 15. Next Recommended Module

**Module 10 — Canonical Company Profile and Organization Information Management.**
