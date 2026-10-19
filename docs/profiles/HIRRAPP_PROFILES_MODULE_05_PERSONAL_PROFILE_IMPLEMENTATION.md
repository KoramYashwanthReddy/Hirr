# HIRRAPP PROFILES — MODULE 05 IMPLEMENTATION REPORT
## Core Personal Profile and Account Identity Management

---

### Section A — Implementation Summary

Module 05 establishes the authoritative boundary and bidirectional data synchronization between **Account Identity** (`com.hyrrapp.modules.auth.entity.User`, backing table `users`) and the **Personal Profile** (`com.hyrrapp.modules.user.entity.UserProfile`, backing table `user_profiles`).

Key capabilities delivered:
1. **Strict 1:1 Lifecycle Alignment**: Maintained exactly one canonical `UserProfile` record per `User` account via `getOrCreateProfile(User user)`.
2. **Race-Condition-Resilient Initialization**: Handled concurrent profile initialization races using Spring's `DataIntegrityViolationException` catch and fallback query, guaranteeing idempotent behavior without dirty states or duplicate profiles.
3. **Bidirectional Identity Synchronization**: Synchronized overlapping fields (`firstName`, `lastName`, composite `name`, `headline/title`, `aboutSummary/bio`, `city/workLocation`, `phone`) between `ProfileServiceImpl` and `UserServiceImpl` while maintaining canonical ownership rules.
4. **Account Boundary Immunity**: Protected core account identity fields (`id`, `userId`, `password`, `role`, `active`, `enabled`, `deleted`) from client-supplied profile request payloads.
5. **Ownership & IDOR Protection**: Authenticated personal profile access resolves the caller strictly from Spring Security's `UserPrincipal`, ignoring any spoofed client IDs.
6. **Privacy Enforcement**: Enforced `publicVisibility` rules in profile views such that private profiles omit career and education histories for unauthenticated or non-owner viewers.
7. **Frontend Preservation**: Preserved 100% of existing Vanilla JavaScript, CSS, and HTML design conventions in `user-profile` and `view-profile` pages without introducing foreign frameworks.

---

### Section B — Existing Architecture

The HirrApp Profiles Platform defines two distinct entities representing account identity versus personal candidate presentation:

#### 1. Account Identity Entity: `com.hyrrapp.modules.auth.entity.User`
- **Table**: `users`
- **Primary Key**: `id BIGSERIAL`
- **Responsibilities**:
  - Authentication credentials (`email`, `password`)
  - Global authorization roles (`Role` enum: `USER`, `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`)
  - Account lifecycle and flags (`enabled`, `active`, `twoFactorEnabled`, `deleted`)
  - Basic identity attributes (`firstName`, `lastName`, `name`, `phone`, `bio`, `title`, `workLocation`)

#### 2. Personal Profile Entity: `com.hyrrapp.modules.user.entity.UserProfile`
- **Table**: `user_profiles`
- **Primary Key**: `id BIGSERIAL`
- **Foreign Key**: `user_id BIGINT UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE`
- **Responsibilities**:
  - Detailed professional headline (`headline`)
  - Extended professional summary (`aboutSummary`)
  - Granular geographical location (`country`, `state`, `city`, `postalCode`)
  - Candidate availability status (`currentStatus`: `LOOKING_FOR_JOB`, `OPEN_TO_OFFERS`, etc.)
  - Privacy and recruitment discovery signals (`publicVisibility`, `shareUpdates`, `recruiterSignal`)
  - Navigation parent for 1:N career sections (experience, education, skills, certifications, projects, etc.)

---

### Section C — Canonical Field Ownership

To eliminate divergence between `users` and `user_profiles`, authoritative ownership is defined as follows:

| Field | Canonical Owner | Secondary Storage | Sync Strategy |
| :--- | :--- | :--- | :--- |
| **Email** | `users.email` | None | Immutable from profile endpoints. Changes require account security workflow. |
| **Password Hash** | `users.password` | None | Strictly forbidden from profile payloads. |
| **Global Role** | `users.role` | None | Controlled exclusively by administrative RBAC. |
| **Account Status** | `users.enabled` | None | Controlled exclusively by Auth/Admin modules. |
| **First Name** | `users.first_name` | `user_profiles.first_name` | Synchronized bidirectionally on header intro or user updates. |
| **Last Name** | `users.last_name` | `user_profiles.last_name` | Synchronized bidirectionally on header intro or user updates. |
| **Full Name** | `users.name` | Derived (`fName + " " + lName`) | Calculated and saved whenever first/last names change. |
| **Headline / Title** | `user_profiles.headline` | `users.title` | Authoritatively updated via Profile API; mirrored to `users.title`. |
| **Bio / Summary** | `user_profiles.about_summary` | `users.bio` | Authoritatively updated via Profile API; mirrored to `users.bio`. |
| **City / Location** | `user_profiles.city` | `users.work_location` | Authoritatively updated via Profile API; mirrored to `users.work_location`. |
| **Phone** | `users.phone` | `user_profiles.phone` | Updated via Contact Info or Account settings; synchronized bidirectionally. |
| **Visibility / Signals**| `user_profiles.public_visibility` | None | Exclusively managed by `UserProfile`. |

---

### Section D — API Endpoints

The core personal profile and account identity endpoints operate as follows:

| Method | Endpoint | Purpose | Authentication | Authorization | Request DTO | Response DTO | Expected Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **GET** | `/api/profile` | Retrieve caller's personal profile (auto-initializes if missing) | Bearer JWT | Authenticated User | None | `FullProfileResponse` | `200 OK`, `401 Unauthorized` |
| **GET** | `/api/users/me/profile` | Alias for `/api/profile` | Bearer JWT | Authenticated User | None | `FullProfileResponse` | `200 OK`, `401 Unauthorized` |
| **GET** | `/api/users/me` | Retrieve account identity details | Bearer JWT | Authenticated User | None | `UserResponse` | `200 OK`, `401 Unauthorized` |
| **PUT** | `/api/users/me` | Update basic account identity & sync to profile | Bearer JWT | Authenticated User | `UserUpdateRequest` | `UserResponse` | `200 OK`, `400 Bad Request` |
| **PUT** | `/api/profile/header-intro` | Update personal profile header, name, headline, location | Bearer JWT | Authenticated User | `HeaderIntroRequest` | `FullProfileResponse` | `200 OK`, `400 Bad Request` |
| **PUT** | `/api/profile/about` | Update personal profile summary/bio | Bearer JWT | Authenticated User | `AboutRequest` | `FullProfileResponse` | `200 OK`, `400 Bad Request` |
| **PUT** | `/api/profile/contact-info` | Update contact information (phone, address, website) | Bearer JWT | Authenticated User | `ContactInfoRequest` | `FullProfileResponse` | `200 OK`, `400 Bad Request` |
| **PUT** | `/api/profile/preferences` | Update career status, visibility, recruiter signals | Bearer JWT | Authenticated User | `PreferencesRequest` | `FullProfileResponse` | `200 OK`, `400 Bad Request` |
| **GET** | `/api/profile/user/{userId}` | View candidate profile with privacy enforcement | Optional Bearer JWT | Public / Authenticated | None | `FullProfileResponse` | `200 OK`, `404 Not Found` |

---

### Section E — Persistence and Transactions

1. **Transaction Boundaries**:
   - Retrieval queries (`getFullProfile`, `getCurrentUserProfile`) are marked `@Transactional(readOnly = true)`.
   - Update and initialization routines (`createDefaultProfile`, `updateHeaderIntro`, `updateCurrentUserProfile`) are marked `@Transactional` to guarantee atomicity across both `users` and `user_profiles` tables.
2. **Safe Concurrent Initialization**:
   ```java
   private UserProfile getOrCreateProfile(User user) {
       return userProfileRepository.findByUserId(user.getId())
               .orElseGet(() -> {
                   try {
                       return createDefaultProfile(user);
                   } catch (DataIntegrityViolationException ex) {
                       return userProfileRepository.findByUserId(user.getId())
                               .orElseThrow(() -> ex);
                   }
               });
   }
   ```
   If two concurrent requests simultaneously trigger profile initialization for a newly registered user, the unique constraint `uk_user_profiles_user_id` rejects the second write with a `DataIntegrityViolationException`. The fallback block catches this exception and returns the newly persisted record created by the winning transaction.
3. **Preservation of Unmodified Fields**:
   - Updates apply partial field mutation on existing JPA entities loaded in the current persistence context, ensuring omitted DTO fields never overwrite existing database columns with null.

---

### Section F — Security and Privacy

1. **Ownership Enforcement & IDOR Prevention**:
   - Profile modification endpoints (`/api/profile/*` and `/api/users/me`) do not accept a `userId` parameter in the path or body. The target entity is resolved solely via `@AuthenticationPrincipal UserPrincipal userPrincipal` or `SecurityContextHolder`.
2. **Protected Account Fields Immunity**:
   - Profile request DTOs (`HeaderIntroRequest`, `AboutRequest`, `ContactInfoRequest`, `PreferencesRequest`) declare zero administrative or authentication fields.
   - Any attempt to send `id`, `userId`, `password`, `role`, `enabled`, or `deleted` in request payloads is ignored by Jackson deserialization and cannot reach database persistence.
3. **Privacy and Public Visibility**:
   - When retrieving another user's profile via `/api/profile/user/{userId}` or `/api/profile/view/{userId}`, the system inspects `userProfile.getPublicVisibility()`.
   - If `publicVisibility` is `false` and the caller is not the profile owner, detailed career sections (experiences, educations, certifications, skills, etc.) are cleared, and `aboutSummary` is sanitized to indicate a private profile.

---

### Section G — Frontend Integration

Frontend pages interacting with the core personal profile APIs were audited and verified:
1. **`src/main/resources/static/app/user/user-profile/`**:
   - Script: `user-profile.api.js` loads caller data via `GET /api/profile` and commits changes to `/api/profile/header-intro`, `/api/profile/about`, etc.
   - Preserved existing Vanilla JS DOM updates, tab switching, and modal dialogs.
2. **`src/main/resources/static/app/user/view-profile/`**:
   - Script: `view-profile.js` consumes `GET /api/profile/user/{userId}`.
   - Accurately renders profile headers, follower badges, and honors privacy limitations when viewing private profiles.
3. **Design System Preservation**:
   - Zero changes made to CSS styling, colors, typography, or DOM structure. No external frameworks were introduced.

---

### Section H — Automated Tests

All tests were executed against the codebase using the Maven wrapper:

```bash
.\mvnw.cmd test "-Dtest=PersonalProfileAndAccountIdentityTest,ProfileDatabaseSchemaAndIntegrityTest,ProfileApiContractsAndValidationTest,CanonicalProfileDataArchitectureTest"
```

**Results:**
- `CanonicalProfileDataArchitectureTest`: 7 tests run, 0 failures, 0 errors.
- `PersonalProfileAndAccountIdentityTest`: 8 tests run, 0 failures, 0 errors.
  1. `testRetrieveExistingProfile`: Verifies caller profile retrieval and DTO mapping.
  2. `testLazyProfileInitializationWhenMissing`: Verifies default initialization with defaults (`India`, `Bengaluru`, `LOOKING_FOR_JOB`).
  3. `testConcurrentProfileInitializationRaceResolution`: Verifies `DataIntegrityViolationException` recovery.
  4. `testUpdateHeaderIntroSynchronizesUserEntity`: Verifies bidirectional sync of names, headline, city.
  5. `testUpdateAboutSummarySynchronizesUserBio`: Verifies bio/summary synchronization.
  6. `testUpdateContactInfoPreservesUnmodifiedFields`: Verifies partial update preservation.
  7. `controllerResolvesAuthenticatedCallerFromPrincipal`: Verifies IDOR protection via `UserPrincipal`.
  8. `protectedFieldsImmunity`: Verifies request DTO reflection safety against role/password tampering.
- `ProfileApiContractsAndValidationTest`: 9 tests run, 0 failures, 0 errors.
- `ProfileDatabaseSchemaAndIntegrityTest`: 10 tests run, 0 failures, 0 errors.
- **Combined Module 01-05 Test Run:** **34 tests run, 0 failures, 0 errors**.
- **Auth Regression Test Run (`AuthServiceTest`, `UserMapperTest`):** **14 tests run, 0 failures, 0 errors**.

---

### Section I — Files Changed

| File | Change Type | Reason |
| :--- | :--- | :--- |
| `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java` | Modified | Added race-condition-safe profile initialization fallback, default initialization parameters, input trimming, and identity synchronization to `User` entity. |
| `src/main/java/com/hyrrapp/modules/user/service/impl/UserServiceImpl.java` | Modified | Added `@Autowired(required = false) UserProfileRepository` to synchronize account identity updates (`firstName`, `lastName`, `phone`, `bio`, `title`, `workLocation`) to `UserProfile`. |
| `src/test/java/com/hyrrapp/modules/profile/PersonalProfileAndAccountIdentityTest.java` | Created | Comprehensive unit and architecture test suite for Module 05 requirements. |
| `src/test/java/com/hyrrapp/modules/auth/service/AuthServiceTest.java` | Modified | Synchronized `testLoginSuccess` mock with `userRepository.findById` to maintain auth test suite compatibility. |
| `HIRRAPP_PROFILES_MODULE_05_PERSONAL_PROFILE_IMPLEMENTATION.md` | Created | Complete implementation report for Module 05. |

---

### Section J — Remaining Work

Requirements outside the core personal profile boundary remain assigned to their designated roadmap modules:
- **Module 06**: Experience, Employment History, Career Progression, and Job Role Verification.
- **Module 07**: Education, Academic Credentials, Degrees, and Institutional Verification.
- **Module 08**: Skills Matrix, Endorsements, Assessment Badges, and Competency Mapping.
- **Module 09**: Licenses, Certifications, Issuing Organizations, and Expiration Tracking.
- **Module 10**: Projects, Portfolios, Publications, Patents, and Creative Works.
- **Modules 15–19**: Comprehensive Section-Level Privacy, Visibility Governance, and Data Retention.

---

### Section K — Readiness for Module 06

**Module 05 is complete, verified, and ready.**
The authoritative 1:1 account-to-profile relationship, race-condition handling, identity synchronization, and ownership security are established. The platform is ready for Module 06 (Experience, Employment History, and Career Progression).
