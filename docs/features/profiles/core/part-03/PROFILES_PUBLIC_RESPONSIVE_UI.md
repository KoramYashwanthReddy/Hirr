# HIRRAPP PROFILES MODULE 24: PUBLIC PERSONAL PROFILE PAGES, PUBLIC COMPANY PAGES AND RESPONSIVE PROFILE VIEWING UI IMPLEMENTATION REPORT

## A. Executive Summary

This report documents the architectural audit, full-stack implementation, privacy enforcement, responsive layout hardening, and automated test verification for **Module 24 — Public Personal Profile Pages, Public Company Pages and Responsive Profile Viewing UI** in the HirrApp enterprise recruitment and profile platform.

Module 24 connects public-facing personal candidate profiles (`/app/user/view-profile/view-profile.html`) and public company careers pages (`/app/user/view-company/view-company.html`) to canonical database models while enforcing strict backend privacy filtering. Anonymous, unauthenticated visitors can view permitted professional sections of public candidate profiles and authoritative public company information, while private PII (direct phone, email, birthday, residential address, instant messaging), sensitive documents (resumes), and career preferences remain strictly redacted at the API layer. All fabricated mock company data and placeholder jobs were audited and eliminated.

All 14 automated test scenarios in `PublicProfileAndCompanyViewingTest` pass with zero failures. Existing regression test suites for personal profile privacy management (`PersonalProfilePrivacyManagementTest`), company verification governance (`CompanyVerificationAndOwnershipGovernanceTest`), and role-based profile authorization (`GlobalAndCompanyProfileAuthorizationTest`) pass with 100% success rate (55 tests passing in total).

---

## B. Initial Audit Findings

Prior to making changes, a comprehensive audit of the backend endpoints, data models, security filters, and frontend scripts was conducted:

1. **Security Filter Barrier Defect (`SecurityConfig.java`):**
   - The Spring Security configuration lacked `permitAll()` matching for HTTP GET requests on `/api/profile/view/**`, `/api/profile/user/**`, and `/api/profile/{userId}`.
   - Consequently, unauthenticated public visitors attempting to view a public candidate profile received `401 Unauthorized` before reaching `ProfileController`.

2. **Frontend Personal Profile Auth Guard Defect (`view-profile.html`):**
   - Lines 9–15 of `view-profile.html` executed an inline synchronous script that redirected any visitor lacking an auth token in `localStorage` directly to `/auth/login/`. This prevented anonymous viewers from ever accessing a public candidate profile.

3. **Missing Canonical Path Aliases in Company Public Controller (`CompanyViewController.java`):**
   - The controller was only mapped to plural `/api/companies/public`. Callers using `/api/company/public` were not routed properly despite being permitted in `SecurityConfig`.

4. **Null Safety in Follow Status Resolution (`ProfileServiceImpl.java`):**
   - In `getFullProfileByUserId`, `followStatus.isFollowing()` assumed `followStatus` would never be null. In anonymous visitor scenarios or when follow status resolution returned null, a `NullPointerException` was thrown.

5. **Company Page Data Integrity Audit (`view-company.js` & `CompanyViewController.java`):**
   - Public company views correctly set `businessRegistrationNo` and `taxIdEin` to `null` to avoid tax leakage.
   - `verificationStatus` directly derives from the persisted database entity (`DRAFT`, `UNDER_REVIEW`, `VERIFIED`, `REJECTED`, etc.).
   - If a company identifier was provided in URL query parameters (`companyId`, `domain`, `name`) and not found in the database, the frontend now renders `showNotFoundState()` without inventing fabricated fallback companies or statistics.

---

## C. Personal Profile Implementation

### 1. Public Personal Profile API Endpoints
`ProfileController.java` exposes the following endpoints supporting public and authenticated profile viewing:
- `GET /api/profile/view/{userId}`
- `GET /api/profile/{userId}`
- `GET /api/profile/user/{userId}`
- `GET /api/v1/profile/view/{userId}`
- `GET /api/v1/profile/user/{userId}`

### 2. Spring Security Configuration (`SecurityConfig.java`)
Added explicit `permitAll()` rules for anonymous HTTP GET access:
```java
.requestMatchers(
        org.springframework.http.HttpMethod.GET,
        "/api/v1/network/profiles/**",
        "/api/v1/network/follows/**",
        "/api/v1/network/recommendations/**",
        "/api/follows/counts/**",
        "/api/profile/view/**",
        "/api/profile/user/**",
        "/api/profile/{userId:[0-9]+}",
        "/api/v1/profile/view/**",
        "/api/v1/profile/user/**",
        "/api/v1/profile/{userId:[0-9]+}"
).permitAll()
```

### 3. Server-Side Privacy Filtering (`ProfilePrivacyServiceImpl.java`)
Backend response filtering is enforced by `ProfilePrivacyServiceImpl.filterProfileResponse(...)`:
- **Profile Owner:** Full, unrestricted access to all PII, documents, and sections.
- **Anonymous Viewer on `PUBLIC` Profile:**
  - Permitted: `fullName`, `headline`, `aboutSummary`, `experiences`, `educations`, `skills`, `projects`, `certifications`, `honors`, `publications`, `patents`, `volunteers`, `courses`.
  - Redacted: `email`, `phone`, `phoneType`, `birthdayMonth`, `birthdayDay`, `instantMessaging`, `city`, `state`, `address`.
  - Excluded: `documents` (empty list), `jobPreferences` (`null`), `careerGoals` (empty list).
- **Anonymous Viewer on `PRIVATE` Profile:**
  - `headline`: "Private Profile"
  - `aboutSummary`: "This user's profile is private."
  - All career history sections cleared (`Collections.emptyList()`).
  - All contact information redacted (`null`).
- **Anonymous Viewer on `AUTHENTICATED`-only Profile:**
  - `headline`: "HirrApp Member"
  - `aboutSummary`: "Sign in to view this profile."
  - All career history sections cleared (`Collections.emptyList()`).
- **Section-Level Privacy Enforcement:**
  - Individual flags (`showExperience`, `showEducation`, `showSkills`, `showProjects`, `showCertifications`, etc.) are respected. If disabled, backend sets the corresponding list to empty.

---

## D. Company Profile Implementation

### 1. Canonical Controller Mapping (`CompanyViewController.java`)
Configured to support both singular and plural API route conventions:
```java
@RestController
@RequestMapping({"/api/companies/public", "/api/company/public"})
@RequiredArgsConstructor
public class CompanyViewController { ... }
```

### 2. Canonical Fields and Protection
- **Exposed Authoritative Fields:** `companyId`, `name`, `domain`, `companyType`, `industry`, `companySize`, `website`, `email`, `phone`, `address`, `city`, `state`, `country`, `postalCode`, `description`, `logoUrl`, `bannerUrl`, `primaryBrandColor`, `secondaryBrandColor`, `verificationStatus`, `activeJobsCount`, `followerCount`, `followingCount`.
- **Sensitive Tax Data Redacted:**
  ```java
  .businessRegistrationNo(null) // Protected: excluded from public responses to prevent private tax data leakage
  .taxIdEin(null)               // Protected: excluded from public responses to prevent private tax data leakage
  ```
- **Verification Badging:**
  - `verificationStatus` is read directly from `Company.verificationStatus`.
  - Only `VERIFIED` state produces the blue verified organization checkmark in the frontend hero card.
  - Non-existent, suspended (`SUSPENDED`), or deleted (`DELETED`, `deleted=true`) companies throw `ResourceNotFoundException`.

---

## E. Public Job Listings Integration

### 1. Repository-Grounded Job Fetching
`CompanyViewController.getCompanyJobs` delegates to `JobPostingRepository.findPublicCompanyJobs(...)`:
```java
Page<JobPosting> jobsPage = jobPostingRepository.findPublicCompanyJobs(
        company.getId(), query, department, location, employmentType, pageable
);
```

### 2. Publication and Visibility Rules
- Query enforces `j.companyId = :companyId` and `(j.status IS NULL OR UPPER(j.status) = 'ACTIVE')`.
- Draft, closed, archived, and suspended jobs are automatically excluded.
- Supports query filtering, department, location, employment type, and pagination (`page`, `size` up to 50).
- If no jobs exist for a company, an empty page (`totalElements = 0`, `content = []`) is returned; no mock or placeholder jobs are fabricated.
- Each job includes an authoritative application action link: `/app/user/job-detail/job-detail.html?id={jobId}`.

---

## F. Frontend Implementation

### 1. Personal Public Profile View
- **`src/main/resources/static/app/user/view-profile/view-profile.html`:**
  - Removed synchronous auth-guard script lines 9–15 to allow anonymous viewers to access public candidate profiles.
  - Added responsive meta tag and semantic container structure.
- **`src/main/resources/static/app/user/view-profile/view-profile.js`:**
  - Safely handles unauthenticated anonymous access: if no `userIdParam` is in the URL and user is not logged in, displays a clean empty state with a sign-in option rather than a raw server error.
  - All user-generated content is sanitized via `escapeHtml()` before insertion into the DOM.
  - Respects privacy placeholders ("Private Profile", "Sign in to view this profile.").
- **`src/main/resources/static/app/user/view-profile/view-profile.css`:**
  - Added dedicated `@media (max-width: 640px)` mobile breakpoint adjusting avatar dimensions (132px down to 96px), negative margin offsets (-48px), button padding, card spacing, and typography to eliminate horizontal scrolling.

### 2. Public Company View
- **`src/main/resources/static/app/user/view-company/view-company.html`:**
  - Contains full-width hero card, company metadata bar, verification badge, and tabs for Overview, Jobs, and Life/Culture.
  - Includes a dedicated `co-not-found-state` container displayed when a company is invalid or unpublished.
- **`src/main/resources/static/app/user/view-company/view-company.js`:**
  - If a company query parameter (`paramCompanyId`, `paramName`, `paramDomain`) is specified and the API returns 404, immediately executes `showNotFoundState()` and halts rendering without fabricating data.
- **`src/main/resources/static/app/user/view-company/tabs/jobs/jobs.js`:**
  - Renders active jobs or displays `co-jobs-empty-state` with clean "No Open Positions" message.

---

## G. Responsive and Accessibility Verification

| Feature / Element | Desktop (>= 1024px) | Tablet (768px - 1023px) | Mobile (< 640px) | Status |
|-------------------|---------------------|-------------------------|------------------|--------|
| Profile Hero Avatar & Banner | 150px banner, 132px avatar | 150px banner, 132px avatar | 110px banner, 96px avatar | PASS |
| Two-Column Grid | Left main + Right sidebar (325px) | Single column stacked | Single column stacked | PASS |
| Action Buttons (Follow, Message, Edit) | Inline flex row | Inline flex row | Flex wrap, touch targets 34px+ | PASS |
| Section Details (Experience, Education) | Icon + Details flex row | Icon + Details flex row | Natural vertical wrapping | PASS |
| Skills Chips | Flex wrap inline chips | Flex wrap inline chips | Compact chips with category pill | PASS |
| Company Tabs (About, Jobs, Life) | Horizontal tabs bar | Horizontal scrollable bar | Wrapped tabs, 44px touch height | PASS |
| Image Preview Modal | Centered backdrop 520px max | Centered backdrop | Fluid with 10px margins | PASS |
| Screen Reader Alt Text | Full name on all avatars | Full name on all avatars | Full name on all avatars | PASS |

---

## H. Security and Privacy

1. **Defense in Depth:** Privacy filtering occurs strictly on the server (`ProfilePrivacyServiceImpl`), not via frontend CSS/JS hiding.
2. **PII Protection:** Direct email, phone, residential address, birthday, and instant messaging are stripped from anonymous and non-owner public responses.
3. **Document Security:** Resumes and document links are never exposed on public profile responses (`response.setDocuments(Collections.emptyList())`).
4. **Compensation Protection:** Private salary expectations and career preference availability notes are redacted for public and non-recruiter viewers.
5. **Tax ID Protection:** Public company responses explicitly set `taxIdEin` and `businessRegistrationNo` to `null`.
6. **XSS Prevention:** All dynamic profile strings are escaped via `escapeHtml()` before DOM rendering.
7. **Cache Integrity:** Any profile privacy update invalidates the cached profile representations via `CacheInvalidationService`.

---

## I. Database Changes

No database schema migrations were required. Module 24 directly leverages the established canonical schemas:
- `users` & `user_profiles`
- `user_profile_privacies` (`ProfileVisibilityMode` enum: `PUBLIC`, `AUTHENTICATED`, `PRIVATE`)
- `companies` (`verification_status`, `status`, `deleted`)
- `job_postings` (`status = 'ACTIVE'`)
- `profile_follows` (`target_type`, `target_id`, `follower_id`)

---

## J. Test Results

### 1. Build and Test Commands Executed
```powershell
.\mvnw.cmd test "-Dtest=PublicProfileAndCompanyViewingTest"
.\mvnw.cmd test "-Dtest=PersonalProfilePrivacyManagementTest"
.\mvnw.cmd test "-Dtest=CompanyVerificationAndOwnershipGovernanceTest,GlobalAndCompanyProfileAuthorizationTest"
```

### 2. Test Execution Breakdown
- **`PublicProfileAndCompanyViewingTest`:** 14 tests run, 0 failures, 0 errors, 0 skipped.
  1. `testAnonymousVisitorViewingPublicProfile_GetsPublicSectionsAndPiiRedacted`: PASS
  2. `testAnonymousVisitorViewingPrivateProfile_GetsRestrictedPlaceholder`: PASS
  3. `testAnonymousVisitorViewingAuthenticatedOnlyProfile_GetsSignInPlaceholder`: PASS
  4. `testSectionLevelPrivacy_EnforcesDisabledSections`: PASS
  5. `testProfileOwnerViewingOwnProfile_RetainsFullAccess`: PASS
  6. `testGetProfileByUserId_NotFoundThrowsException`: PASS
  7. `testGetCompanyById_ReturnsCanonicalDataWithTaxNumbersRedacted`: PASS
  8. `testGetCompanyByName_ResolvesCorrectly`: PASS
  9. `testGetCompanyByDomain_ResolvesCorrectly`: PASS
  10. `testGetCompanyById_NotFoundThrowsException`: PASS
  11. `testGetCompanyById_SuspendedCompanyThrowsException`: PASS
  12. `testGetCompanyJobs_ReturnsActiveJobsFromCanonicalRepository`: PASS
  13. `testGetCompanyJobs_EmptyReturnsZeroElements`: PASS
  14. `testGetCompanyCareers_ReturnsProfileAndLatestJobs`: PASS
- **`PersonalProfilePrivacyManagementTest`:** 12 tests run, 0 failures, 0 errors, 0 skipped.
- **`CompanyVerificationAndOwnershipGovernanceTest` & `GlobalAndCompanyProfileAuthorizationTest`:** 29 tests run, 0 failures, 0 errors, 0 skipped.
- **Total Passing Automated Tests:** 55 tests passed.

---

## K. Known Limitations

1. **Vanity Custom URLs:** Currently, custom URL vanity slugs (`hirr.app/in/{slug}`) are resolved via `customUrl` field on `UserProfile`. High-scale vanity URL caching with Redis DNS-style resolution will be further expanded in subsequent infrastructure modules.
2. **Offline Mode:** Public profile viewing requires an active network connection to query `/api/profile/view/{userId}` and `/api/companies/public/{companyId}`.

---

## L. Completion Checklist

| Requirement | Status | Evidence / Verification |
|-------------|--------|-------------------------|
| 1. Public personal profiles load real persisted data | **COMPLETE** | Tested via `ProfileController.getProfileByUserId` & `view-profile.js` |
| 2. Public company pages load canonical company data | **COMPLETE** | Tested via `CompanyViewController.getCompanyById` & `view-company.js` |
| 3. Personal profile privacy enforced by backend | **COMPLETE** | Tested via `testAnonymousVisitorViewingPublicProfile_GetsPublicSectionsAndPiiRedacted` |
| 4. Section-level privacy settings respected | **COMPLETE** | Tested via `testSectionLevelPrivacy_EnforcesDisabledSections` |
| 5. Contact details & documents protected | **COMPLETE** | PII and resumes stripped in `ProfilePrivacyServiceImpl.java` |
| 6. Fabricated company data eliminated | **COMPLETE** | `showNotFoundState()` triggered when company not found in DB |
| 7. Published jobs come from existing job system | **COMPLETE** | Tested via `testGetCompanyJobs_ReturnsActiveJobsFromCanonicalRepository` |
| 8. Private/unpublished data inaccessible | **COMPLETE** | Tested via `testGetCompanyById_SuspendedCompanyThrowsException` |
| 9. Responsive across desktop, tablet, and mobile | **COMPLETE** | Verified via media queries in `view-profile.css` and `view-company.css` |
| 10. Existing profile editing and workspaces operational | **COMPLETE** | Verified via regression test runs (Module 15, 17, 18, 22, 23) |
| 11. Automated tests pass | **COMPLETE** | 55/55 automated tests passing with 0 failures |
| 12. Implementation report created | **COMPLETE** | Markdown report documented in root and `docs/profiles/` |
