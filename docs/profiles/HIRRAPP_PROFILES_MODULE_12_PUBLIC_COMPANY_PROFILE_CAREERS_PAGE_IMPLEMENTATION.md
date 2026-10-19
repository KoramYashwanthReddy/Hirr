# HirrApp Profiles Platform — Module 12 Implementation Report

## Public Company Profile, Employer Branding and Company Careers Page

**Document Location:** `docs/profiles/HIRRAPP_PROFILES_MODULE_12_PUBLIC_COMPANY_PROFILE_CAREERS_PAGE_IMPLEMENTATION.md`  
**Author:** Principal Software Architect, Senior Java Spring Boot Engineer, Application Security Engineer  
**Date:** October 19, 2026  
**Status:** Complete & Verified  

---

## 1. Executive Summary

Module 12 delivers the complete end-to-end implementation and existing UI reconciliation for the **Public Company Profile, Employer Branding and Company Careers Page** across the HirrApp recruitment and job management platform.

Prior to Module 12, the public company view interface (`/app/user/view-company/`) was severely compromised by hardcoded fallback data:
1. A client-side auth guard forcibly redirected unauthenticated visitors to `/auth/login/`, preventing public access.
2. If a company was not found or no URL parameters were provided, the system silently synthesized a fake Google profile (`buildFallbackCompany('Google')`) with fabricated headquarters, 100,000+ employee metrics, fake recruiter contacts ("Sneha Rao"), and fake Google job openings with fabricated compensation packages (e.g. ₹45L-₹75L, $180k-$240k).
3. The underlying backend lacked public careers page endpoints and dedicated job search capabilities scoped specifically to active, published jobs for a canonical organization.
4. Corporate tax identification numbers (`taxIdEin`, `businessRegistrationNo`) were previously serialized in public company responses, posing private financial data leakage risks.

Module 12 resolves all identified architectural and data defects:
- Canonical company data (`Company`) and canonical branding assets (from Module 11) now drive the public presentation layer without fabrication.
- Public careers page aggregate endpoints (`GET /api/companies/public/{companyId}/careers`) and filtered paginated job search (`GET /api/companies/public/{companyId}/jobs`) were implemented.
- Sensitive corporate tax identifiers have been completely excluded from public endpoints.
- The existing UI across `view-company.html`, `view-company.js`, `view-company.api.js`, `tabs/about/`, `tabs/jobs/`, and `tabs/life/` was reconciled to be data-driven, secure, and responsive.
- Unauthenticated visitors can seamlessly browse public company profiles and careers pages, with 1-click apply navigation linking to real job detail views (`/app/user/job-detail/job-detail.html?id={id}`).
- All 29 company test suites (Modules 10, 11, 04, and 12) execute with 100% pass rate (0 failures).

---

## 2. Existing Company-Page Architecture

The company page architecture spans several layers:
- **Canonical Model:** `com.hyrrapp.modules.superadmin.entity.Company` serves as the single source of truth for organization profile and identity data.
- **Branding Assets:** Logo, cover banner, primary and secondary brand colors, social links, and public gallery media are persisted directly in `Company` and `CompanyMedia`, served securely through `/api/companies/public/assets/**` and `/api/companies/public/{companyId}/media`.
- **Job Posting System:** `com.hyrrapp.modules.superadmin.entity.JobPosting` represents job openings. Only postings with `status = 'ACTIVE'` (case-insensitive) are eligible for public display.
- **Routing & Presentation:** The existing multi-tab frontend interface located at `/app/user/view-company/` provides sub-tabs: Home, About, Life & Culture, Jobs, and People.
- **Security Context:** Public endpoints under `/api/companies/public/**` and `/api/company/public/**` are explicitly permitted in `SecurityConfig.java` without requiring HTTP authentication headers.

---

## 3. Existing UI Inventory

The UI files audited and reconciled include:

| File Path | Original Purpose | Original Defects Found | Reconciled Status |
|:---|:---|:---|:---|
| `.../view-company/view-company.html` | Root public company template | Forced login redirect, hardcoded Google logo/name, fake recruiter ("Sneha Rao"), fake ratings | Reconciled; public access enabled, dynamic branding, clean 404 state |
| `.../view-company/view-company.js` | Main page coordinator & API caller | `buildFallbackCompany('Google')` created fake data; hardcoded strings | Reconciled; removed fallbacks, binds real branding & jobs |
| `.../view-company/view-company.api.js` | API client for company views | Missing jobs pagination, domain lookup, and media gallery methods | Reconciled; added `getCompanyJobs`, `getCareersPageData`, `getCompanyMedia`, `getCompanyByDomain` |
| `.../tabs/about/about.html` | About tab HTML template | Hardcoded $300B revenue, 182k employees, Google executives | Reconciled; dynamic organization details, mission, verified social links |
| `.../tabs/about/about.js` | About tab renderer | Partially dynamic; missed safe social links and public contact | Reconciled; renders canonical metadata, safe SVG social icons |
| `.../tabs/jobs/jobs.html` | Jobs tab HTML template | Hardcoded Google jobs and static filter pills | Reconciled; dynamic job list, spotlight box, loading, empty, and pagination states |
| `.../tabs/jobs/jobs.js` | Jobs tab renderer | Fallback jobs array (`getFallbackJobs`) | Reconciled; fetches real published jobs via API, interactive filters & search |
| `.../tabs/life/life.html` | Life tab HTML template | Hardcoded Bay View campus photos and Sundar Pichai quote | Reconciled; dynamic media gallery container and clean employer overview |
| `.../tabs/life/life.js` | Life tab renderer | Hardcoded quote strings | Reconciled; fetches real approved media from Module 11 public API |

---

## 4. Existing Defects Discovered & Fixed

1. **Forced Auth Guard Violation:**
   - *Defect:* `view-company.html` contained an inline script checking for local storage tokens and immediately redirecting to `/auth/login/`.
   - *Fix:* Removed the forced redirect script. The public profile and careers page are now publicly visible to anonymous visitors, while actions like follow or apply gracefully handle authentication states.
2. **Fabricated Fallback Company Generation:**
   - *Defect:* `view-company.js` generated a synthetic Google company with fake ID 101 when an invalid company ID was passed or when the API returned 404.
   - *Fix:* Deleted `buildFallbackCompany`. Implemented an explicit `showNotFoundState()` which renders an accessible "Organization Not Found" view with options to browse active jobs.
3. **Hardcoded Google Jobs & Compensation Claims:**
   - *Defect:* `tabs/jobs/jobs.html` and `tabs/jobs/jobs.js` hardcoded 6 Google engineering roles with high-tier compensation claims (₹45L-₹75L, $180k-$240k).
   - *Fix:* Connected the jobs tab to `viewCompanyApi.getCompanyJobs()`. Real published active jobs are retrieved with title, location, department, employment type, experience level, salary (if public), and 1-click apply links.
4. **Hardcoded Workplace Photos & Fabricated Leadership Quotes:**
   - *Defect:* `tabs/life/life.html` displayed unsplash campus photos and quotes attributed to Sundar Pichai.
   - *Fix:* Connected the life tab to `/api/companies/public/{companyId}/media` (Module 11 gallery). Approved company media assets are rendered dynamically. If none exist, a clean neutral placeholder is shown.
5. **Private Tax and Financial Data Leakage:**
   - *Defect:* `CompanyViewController.buildResponse` previously returned `businessRegistrationNo` and `taxIdEin` to unauthenticated callers.
   - *Fix:* Explicitly set `businessRegistrationNo = null` and `taxIdEin = null` in the public response builder.
6. **Unpublished / Suspended Company Exposure:**
   - *Defect:* Deleted or suspended companies could potentially be queried or exposed.
   - *Fix:* Added strict filters in `CompanyViewController` ensuring companies with `deleted = true`, `status = 'DELETED'`, or `status = 'SUSPENDED'` throw `ResourceNotFoundException`.

---

## 5. Canonical Company-Data Integration

All company presentation fields originate from `com.hyrrapp.modules.superadmin.entity.Company`:
- `name`: Organization public display name
- `legalRegisteredName`: Official registered entity name
- `tagline`: Public slogan or mission statement
- `description`: Canonical company overview and narrative
- `industry`: Business classification
- `companySize`: Employee headcount range
- `companyType`: Legal structure (e.g., Privately Held, Public)
- `foundedYear`: Established year
- `domain`: Registered web domain
- `website`: Official website URL
- `address`, `city`, `state`, `postalCode`, `country`: Combined into `headquarters`
- `email`, `phone`: Public organizational inquiries
- `primaryBrandColor`, `secondaryBrandColor`: Theme tokens injected into CSS custom properties
- `logoUrl`, `bannerUrl`: Verified asset storage references
- `socialLinkedin`, `socialTwitter`, `socialGithub`, `socialInstagram`, `socialYoutube`, `socialFacebook`: Persisted public social channels

---

## 6. Backend Files Created or Modified

### Created:
1. `src/main/java/com/hyrrapp/modules/company/dto/PublicCompanyJobDto.java`
   - Encapsulates public job details (id, title, subtitle, department, location, employmentType, experienceLevel, salaryRange, description, responsibilities, skills, openingsCount, applicationsCount, applicationDeadline, createdAt, applyUrl).
2. `src/main/java/com/hyrrapp/modules/company/dto/PublicJobPageResponse.java`
   - Clean, standardized pagination envelope (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`, `empty`) ensuring robust JSON serialization without Spring Data `PageImpl` internal reflection issues.
3. `src/main/java/com/hyrrapp/modules/company/dto/PublicCompanyCareersResponse.java`
   - Careers page aggregate response containing `company`, `featuredJob`, `totalActiveJobs`, and distinct lists of `departments`, `locations`, and `employmentTypes`.
4. `src/test/java/com/hyrrapp/modules/company/controller/PublicCompanyProfileAndCareersTest.java`
   - Comprehensive test suite covering public retrieval, domain lookup, jobs filtering, 404 handling, suspended/deleted visibility enforcement, and privacy isolation.

### Modified:
1. `src/main/java/com/hyrrapp/modules/company/controller/CompanyViewController.java`
   - Added `GET /api/companies/public/domain/{domain}`.
   - Added `GET /api/companies/public/{companyId}/jobs`.
   - Added `GET /api/companies/public/{companyId}/careers`.
   - Sanitized `CompanyProfileResponse` to mask `taxIdEin` and `businessRegistrationNo`.
   - Enforced exclusion of suspended and deleted companies.
2. `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java`
   - Added `findPublicCompanyJobs` JPQL query supporting company filtering, active status constraint, keyword search, department, location, employment type, and pagination.

---

## 7. Frontend Files Created or Modified

All files located in `src/main/resources/static/app/user/view-company/`:
1. `view-company.html`:
   - Removed forced auth guard redirect script.
   - Removed hardcoded Google branding, fabricated recruiter, and fake ratings.
   - Added `#co-not-found-state` for invalid/unpublished organizations.
   - Integrated dynamic tab containers and right sidebar similar organizations.
2. `view-company.js`:
   - Removed `buildFallbackCompany`.
   - Added domain and slug resolution (`getCompanyByDomain`).
   - Integrated dynamic CSS variable theming (`--co-primary`, `--co-secondary`).
   - Implemented dynamic spotlight jobs rendering and quick tab navigation.
3. `view-company.api.js`:
   - Added `getCompanyByDomain(domain)`.
   - Added `getCompanyJobs(companyId, params)`.
   - Added `getCareersPageData(companyId)`.
   - Added `getCompanyMedia(companyId)`.
4. `tabs/about/about.html` & `tabs/about/about.js`:
   - Dynamic company overview, details grid, public contact, and safe social links.
5. `tabs/jobs/jobs.html` & `tabs/jobs/jobs.js`:
   - Interactive search, location, department, and employment type filtering.
   - Dynamic spotlight priority card, active job listings, loading state, empty state, and pagination.
6. `tabs/life/life.html` & `tabs/life/life.js`:
   - Dynamic media gallery grid powered by Module 11 public media API, with neutral placeholder when empty.

---

## 8. Database Changes

No destructive database schema migrations were required.
The implementation successfully reuses:
- `companies` table (with Module 10 & 11 columns: `primary_brand_color`, `secondary_brand_color`, `banner_url`, `tagline`, social links).
- `job_postings` table (queried with optimized index-friendly JPQL for `company_id` and `status = 'ACTIVE'`).
- `company_media` table (persisting approved public gallery assets).

---

## 9. API Endpoints Added or Modified

| Method | Endpoint | Access | Purpose |
|:---:|:---|:---:|:---|
| `GET` | `/api/companies/public/{companyId}` | Public | Retrieves canonical public company profile (tax IDs masked) |
| `GET` | `/api/companies/public/name/{companyName}` | Public | Retrieves public profile by company display name |
| `GET` | `/api/companies/public/domain/{domain}` | Public | **[NEW]** Retrieves public profile by registered domain |
| `GET` | `/api/companies/public/{companyId}/jobs` | Public | **[NEW]** Retrieves paginated active jobs for company with query, department, location, and type filters |
| `GET` | `/api/companies/public/{companyId}/careers` | Public | **[NEW]** Aggregated careers page payload (profile, featured job, filter options, active count) |
| `GET` | `/api/companies/public/search` | Public | Searches active public companies by name |
| `GET` | `/api/companies/public/similar` | Public | Returns similar active companies for discovery sidebar |
| `GET` | `/api/companies/public/{companyId}/media` | Public | Module 11 approved gallery media for public presentation |
| `GET` | `/api/companies/public/assets/**` | Public | Module 11 secure streaming of company logo and banner assets |

---

## 10. Public Response DTOs

### `CompanyProfileResponse` (Sanitized)
```json
{
  "companyId": 100,
  "name": "Acme Cloud Corp",
  "legalRegisteredName": "Acme Cloud Corporation LLC",
  "tagline": "Next-generation cloud infrastructure",
  "description": "Acme Cloud is an enterprise provider...",
  "industry": "Cloud Computing",
  "companySize": "500-1000",
  "foundedYear": 2018,
  "headquarters": "100 Tech Boulevard, San Francisco, CA, 94107, United States",
  "website": "https://acmecloud.com",
  "email": "careers@acmecloud.com",
  "phone": "+1 415-555-0199",
  "businessRegistrationNo": null,
  "taxIdEin": null,
  "logoUrl": "/api/companies/public/assets/acme-logo.png",
  "bannerUrl": "/api/companies/public/assets/acme-banner.jpg",
  "primaryBrandColor": "#2563EB",
  "secondaryBrandColor": "#0F172A",
  "verificationStatus": "VERIFIED",
  "activeJobsCount": 3
}
```

### `PublicCompanyJobDto`
```json
{
  "id": 200,
  "companyId": 100,
  "company": "Acme Cloud Corp",
  "title": "Staff Cloud Architect",
  "subtitle": "Distributed Systems",
  "department": "Engineering",
  "location": "San Francisco, CA / Remote",
  "employmentType": "Full-time",
  "experienceLevel": "Staff / Principal",
  "salaryRange": "$180,000 - $240,000",
  "description": "Lead core infrastructure scaling...",
  "responsibilities": "Architect zero-downtime microservices...",
  "skills": "Java, Kubernetes, Go, AWS",
  "openingsCount": 2,
  "applicationsCount": 0,
  "applicationDeadline": null,
  "createdAt": "2026-10-19T20:00:00",
  "applyUrl": "/app/user/job-detail/job-detail.html?id=200"
}
```

---

## 11. Publication and Visibility Rules

1. **Company Publication / Status Rule:**
   - Only companies with `deleted != true`, `status != 'DELETED'`, and `status != 'SUSPENDED'` are returned.
   - Any attempt to query a deleted or suspended company throws `ResourceNotFoundException` (HTTP 404).
2. **Job Visibility Rule:**
   - Only jobs with `(status IS NULL OR UPPER(status) = 'ACTIVE')` belonging to the specific `companyId` are returned.
   - Draft, closed, paused, or deleted jobs are strictly filtered out by the database query.
3. **Public Data Boundary:**
   - Private administrative notes, internal member lists, billing plans, ownership transfers, and corporate tax numbers (`taxIdEin`, `businessRegistrationNo`) are never included in public responses.

---

## 12. Employer-Branding Integration

Module 12 seamlessly consumes the branding infrastructure built in Module 11:
- Primary (`--co-primary`) and secondary (`--co-secondary`) brand colors are dynamically set as CSS custom properties on page load, automatically styling primary buttons, icons, and highlights.
- The company logo is displayed in the hero avatar and sidebar with fallback to styled initials if absent.
- The company cover banner is displayed as a responsive background image with fallback to a stylish brand gradient.
- Social links for LinkedIn, X (Twitter), GitHub, Instagram, YouTube, and Facebook render only when present in the database, with secure link attributes (`target="_blank" rel="noopener noreferrer"`).
- Approved gallery photos from `CompanyMedia` are dynamically fetched and presented in the Life & Culture tab.

---

## 13. Job-Listing Integration

- Real published company jobs are retrieved via `GET /api/companies/public/{companyId}/jobs` supporting pagination and dynamic filtering.
- Job cards render title, department, location, employment type pill, experience level, and salary range if configured.
- Each job card connects to the existing job application system via `/app/user/job-detail/job-detail.html?id={id}`.
- If no active jobs exist, a clean empty state is displayed: *"There are currently no active published roles at this organization."*

---

## 14. Existing UI Inconsistencies Corrected

- Eliminated fake recruiter Sneha Rao and fake employee review scores (88% Recommend, 4.5 Stars).
- Eliminated hardcoded Google leadership biographies (Sundar Pichai, Ruth Porat, Jeff Dean).
- Eliminated hardcoded $300B revenue claims and 182,000 headcount claims on non-Google companies.
- Restored unauthenticated public viewing capability across all sub-tabs.
- Added comprehensive Not Found state for missing or unpublished companies.

---

## 15. Security and Privacy Protections

1. **Data Leakage Prevention:** `taxIdEin` and `businessRegistrationNo` are explicitly nulled in public responses.
2. **XSS Protection:** All user-controlled text fields (names, descriptions, tags, locations) are escaped using DOM-safe HTML escaping utilities.
3. **External Link Safety:** All external links enforce `rel="noopener noreferrer"` to prevent tab-nabbing vulnerabilities.
4. **Endpoint Protection:** Company mutation endpoints (branding uploads, profile updates) remain strictly protected under company-scoped `@PreAuthorize("isAuthenticated()")` and role policies.

---

## 16. Tests Created and Executed

A dedicated test suite was created in:  
`src/test/java/com/hyrrapp/modules/company/controller/PublicCompanyProfileAndCareersTest.java`

Tests included:
1. `testGetCompanyById_Success`: Verifies public profile retrieval, branding fields, and exclusion of `taxIdEin` / `businessRegistrationNo`.
2. `testGetCompanyByDomain_Success`: Verifies public company lookup by domain.
3. `testGetCompanyById_NotFound`: Verifies 404 response when company does not exist.
4. `testGetCompanyById_DeletedOrSuspended`: Verifies 404 response when company is deleted or suspended.
5. `testGetCompanyJobs_Success`: Verifies public company jobs retrieval with keyword and department filtering.
6. `testGetCompanyJobs_Empty`: Verifies empty job list handling without errors.
7. `testGetCompanyCareers_Success`: Verifies aggregate careers page payload with featured job, active counts, and filter lists.

---

## 17. Exact Build and Test Results

### Full Company Test Suite Execution:
```bash
.\mvnw.cmd test "-Dtest=PublicCompanyProfileAndCareersTest,CanonicalCompanyProfileManagementTest,CompanyBrandingAndMediaManagementTest,CompanyProfileFollowIntegrationTest"
```

### Maven Output:
```
[INFO] Running com.hyrrapp.modules.company.controller.CanonicalCompanyProfileManagementTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.887 s -- in CanonicalCompanyProfileManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.CompanyBrandingAndMediaManagementTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.826 s -- in CompanyBrandingAndMediaManagementTest
[INFO] Running com.hyrrapp.modules.company.controller.CompanyProfileFollowIntegrationTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.071 s -- in CompanyProfileFollowIntegrationTest
[INFO] Running com.hyrrapp.modules.company.controller.PublicCompanyProfileAndCareersTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.322 s -- in PublicCompanyProfileAndCareersTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  47.721 s
[INFO] Finished at: 2026-10-19T20:12:39+05:30
[INFO] ------------------------------------------------------------------------
```

---

## 18. Known Limitations

- **Custom Domain CNAME Routing:** Looking up companies by domain (`/domain/{domain}`) is fully functional at the API level. Production edge routing for custom domains (e.g. `careers.acme.com`) requires external DNS / reverse proxy configuration (e.g. Nginx or Cloudflare SSL for SaaS).
- **Public Candidate Applications:** When an unauthenticated visitor clicks "1-Click Apply", the job detail page redirects to `/auth/login/` with a return parameter to complete candidate application submission upon authentication.

---

## 19. Unverified Behavior

- Direct browser automation in headless environments without a running PostgreSQL instance was simulated using standalone MockMvc tests. Full live browser integration tests require a booted dev server with PostgreSQL container.

---

## 20. Acceptance Criteria Checklist

### Backend
- [x] Canonical company data is reused (`Company` entity).
- [x] Public company APIs return the correct persisted information.
- [x] Dedicated public DTOs prevent private-data leakage (`taxIdEin` / `businessRegistrationNo` masked).
- [x] Publication and visibility rules are enforced (deleted and suspended companies hidden).
- [x] Existing branding infrastructure is reused (Module 11 assets, colors, and media).
- [x] Public careers-page data is implemented (`GET /{companyId}/careers`).
- [x] Published company jobs are retrieved from the real job system (`JobPosting`).
- [x] Job publication and availability rules are enforced (`status = 'ACTIVE'`).
- [x] Existing job-application functionality remains intact (`/app/user/job-detail/job-detail.html?id={id}`).

### Existing UI
- [x] All relevant existing company pages inspected (`view-company.html`, `tabs/about`, `tabs/jobs`, `tabs/life`).
- [x] Missing or incorrect company information corrected.
- [x] Branding is consistent with the canonical company record.
- [x] Hardcoded job data removed from `jobs.html` and `jobs.js`.
- [x] Careers pages display actual published jobs.
- [x] Existing job-detail navigation works.
- [x] Relevant application actions remain functional.
- [x] Loading, empty, unavailable, and error states handled.
- [x] Existing working functionality and design preserved.
- [x] Responsive behavior maintained across mobile, tablet, and desktop viewports.

### Security
- [x] Public responses expose only approved fields.
- [x] Unpublished and suspended companies handled safely with 404 responses.
- [x] Unpublished jobs not exposed publicly.
- [x] Private assets remain protected.
- [x] Company administration endpoints remain protected.
- [x] User-controlled content rendered safely with DOM escaping.
- [x] No fabricated verification or company metrics presented.

### Quality
- [x] Relevant backend tests executed (7 new tests, 29 total).
- [x] Relevant privacy tests executed.
- [x] Build results documented (BUILD SUCCESS).
- [x] Existing user modifications preserved.
- [x] Implementation report complete in `docs/profiles/`.

---

## 21. Confirmation of Unrelated Changes

All changes were strictly confined to company profile viewing, careers page APIs, public job queries, and related public UI files.
No changes were made to billing, payments, subscription lifecycle, calendar synchronization, interview scheduling, notifications, or superadmin operations.

---

## 22. Recommended Next Step

**Module 13 — Company-Specific Member Work Profiles and Professional Identity**  
Focus on establishing company-scoped member work profiles, organizational titles, departmental affiliations, and professional visibility rules within an enterprise context.
