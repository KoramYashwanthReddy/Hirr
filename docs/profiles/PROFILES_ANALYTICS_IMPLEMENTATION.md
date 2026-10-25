# HIRRAPP PROFILES PLATFORM — MODULE 29 ANALYTICS IMPLEMENTATION

**Document:** Advanced Profiles Analytics, Insights & Health Monitoring Technical Implementation  
**Module:** Module 29  
**Author:** Principal Software Architect, Senior Java Backend Engineer, Application Security Engineer  
**Date:** October 20, 2026  
**Status:** IMPLEMENTED, TESTED & VERIFIED  

---

## 1. Architecture Overview

Module 29 introduces a unified, multi-tenant analytics layer for candidate profiles, recruiter candidate discovery, company profiles, and platform governance. It eliminates data duplication by calculating deterministic insights directly from canonical entities:
* `UserProfile`
* `UserProfilePrivacy`
* `UserSkill`
* `UserExperience`
* `UserEducation`
* `UserProject`
* `UserCertification`
* `UserDocument`
* `Company`
* `CompanyMember`
* `JobPosting`

The architecture adheres to strict RBAC and company isolation boundaries:
* **Candidate Health:** Private to the candidate (or platform admins). Returns section-level completeness, inventory counts, discoverability readiness, and actionable improvement recommendations.
* **Recruiter Discovery Insights:** Permitted to authorized recruiters, company admins, and owners within active company context. Aggregates top skills, experience brackets, location distributions, and completion histograms. Excludes private profiles and applies k-anonymity (minimum threshold >= 3) to prevent candidate enumeration.
* **Company Profile Health:** Scoped to `COMPANY_OWNER` and `COMPANY_ADMIN`. Evaluates profile fields checklist, branding completeness, team member work profile completion rate, and public careers page readiness.
* **Platform Administration:** Restricted to `ADMIN` and `SUPER_ADMIN`. Evaluates platform-wide completion distributions, document attachment adoption rates, and data integrity health.

---

## 2. API Contracts & Endpoint Specifications

### 2.1 Candidate Profile Health
* **Route:** `GET /api/v1/profile/analytics/health` (Alias: `GET /api/profile/analytics/health`)
* **Auth:** Authenticated (`USER`, `RECRUITER`, `ADMIN`, `SUPER_ADMIN`)
* **Query Parameters:** `userId` (optional; only platform admins can query a foreign user ID)
* **Response DTO:** `CandidateProfileHealthDto`
  - `overallHealthScore`: 0–100 integer
  - `completionPercentage`: 0–100 integer
  - `healthRating`: `EXCELLENT` (>=85), `GOOD` (70-84), `NEEDS_ATTENTION` (50-69), `INCOMPLETE` (<50)
  - `discoverabilityStatus`: `OPTIMAL`, `SEARCHABLE`, `RESTRICTED`, `HIDDEN`
  - `discoverable`: boolean
  - `hasResume`: boolean
  - `visibilityMode`: `PUBLIC`, `AUTHENTICATED`, `PRIVATE`
  - `contactSharingEnabled`: boolean
  - `sectionHealth`: List of `SectionHealthItem` (key, name, earnedScore, maxScore, completenessPercentage, status, description)
  - `recommendations`: List of `ActionableRecommendation` (sectionKey, title, description, priority, actionUrl, potentialPoints)
  - `inventoryCounts`: Map of counts (skills, experiences, educations, projects, certifications, documents)

### 2.2 Recruiter Discovery Analytics
* **Route:** `GET /api/v1/recruiter/analytics/discovery` (Alias: `GET /api/recruiter/analytics/discovery`)
* **Auth:** `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`
* **Headers / Params:** `X-Company-Id` header or `companyId` param, optional `keyword`, `location`, `skill`
* **Response DTO:** `RecruiterDiscoveryAnalyticsDto`
  - `totalDiscoverableCandidates`: count of discoverable non-private candidates
  - `totalPublicProfiles`: count of public visibility candidates
  - `totalCandidatesWithResume`: count of candidates with attached resumes/CVs
  - `topSkills`: List of `SkillDistributionItem` (skillName, candidateCount, percentage)
  - `experienceBrackets`: Map of counts (`ENTRY_0_2_YEARS`, `MID_3_5_YEARS`, `SENIOR_6_8_YEARS`, `LEAD_8_PLUS_YEARS`)
  - `locationDistribution`: Map of top candidate locations
  - `completionDistribution`: Map of completion buckets (`90_100_PERCENT`, `75_89_PERCENT`, `50_74_PERCENT`, `BELOW_50_PERCENT`)
  - `anonymityThresholdApplied`: boolean (true if cohort < 3)
  - `minimumGroupThreshold`: 3

### 2.3 Company Profile Health
* **Route:** `GET /api/v1/company/{companyId}/analytics/profile-health` (Alias: `GET /api/company/{companyId}/analytics/profile-health`)
* **Auth:** `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN`
* **Response DTO:** `CompanyProfileHealthDto`
  - `companyId`, `companyName`
  - `overallHealthScore`: 0–100 integer
  - `healthStatus`: `EXCELLENT`, `GOOD`, `NEEDS_ATTENTION`, `INCOMPLETE`
  - `verificationStatus`: `VERIFIED`, `PENDING`, `UNVERIFIED`
  - `publicReadinessScore`: 0–100 integer
  - `publicCareersPageReady`: boolean
  - `profileCompletenessPercentage`: 0–100 integer
  - `profileFieldsChecklist`: Map<String, Boolean> (name, description, website, industry, companySize, location, foundedYear)
  - `brandingCompletenessPercentage`: 0–100 integer
  - `brandingChecklist`: Map<String, Boolean> (logo, banner, socialLinks)
  - `teamWorkProfileCompletionRate`: 0–100 integer
  - `totalMembers`, `completedWorkProfilesCount`, `activeJobPostingsCount`
  - `actionItems`: List of `CompanyHealthActionItem` (category, title, description, priority, actionUrl, impactScore)

### 2.4 Administrative Profile Health
* **Route:** `GET /api/v1/admin/analytics/profile-health` (Alias: `GET /api/admin/analytics/profile-health`)
* **Auth:** `ADMIN`, `SUPER_ADMIN`
* **Response DTO:** `AdminProfileHealthAnalyticsDto`
  - `totalProfiles`, `completeProfilesCount` (>=80%), `incompleteProfilesCount` (<80%)
  - `averageCompletionPercentage`: double
  - `completionDistribution`: Map (`80_100`, `60_79`, `40_59`, `0_39`)
  - `resumeAttachmentRate`: percentage double
  - `totalProfilesWithResume`: count
  - `averageSkillsPerProfile`: double
  - `totalCompanies`, `verifiedCompaniesCount`, `averageCompanyProfileScore`
  - `companyReadinessDistribution`: Map (`READY`, `PARTIAL`, `INCOMPLETE`)
  - `profilesMissingNameCount`, `dataIntegrityStatus`: `OPTIMAL`, `GOOD`, `ATTENTION_REQUIRED`

---

## 3. Database & Persistence Architecture

* **Zero Schema Alterations:** In accordance with the anti-duplication directive, no redundant tables, shadow copies, or duplicate metrics tables were created.
* **Deterministic Real-Time Computation:** All metrics are calculated directly from active, indexed PostgreSQL tables (`user_profiles`, `user_profile_privacy`, `user_skills`, `companies`, `company_members`).
* **Safe Denominator Protections:** All percentage calculations defensively guard against empty datasets (`Math.max(1, count)`), ensuring zero `ArithmeticException`s or `NaN` values.

---

## 4. Privacy, Security & Company Isolation

1. **Anti-IDOR Defense:** Non-administrators attempting to query foreign user profile health are intercepted and rejected with `AccessDeniedException` (HTTP 403).
2. **Company Boundary Enforcement:** Recruiter discovery insights and company health endpoints enforce `CompanySecurityEvaluator.enforceCompanyRole()` to ensure users belong to the target company.
3. **Data Redaction in Analytics:** No individual candidate PII (names, emails, phone numbers, addresses, resumes) is exposed through discovery analytics.
4. **k-Anonymity Protection:** Cohorts with fewer than 3 candidates flag `anonymityThresholdApplied = true` to prevent indirect identification of individual candidate characteristics.

---

## 5. Frontend Dashboard Integration

1. **Candidate UI (`/app/user/dashboard/dashboard.api.js`):**
   - Added `getProfileHealth()` calling `GET /api/v1/profile/analytics/health`.
2. **Recruiter UI (`/app/recruiter/analytics/analytics.api.js`):**
   - Added `getDiscoveryAnalytics(companyId, filters)` calling `GET /api/v1/recruiter/analytics/discovery`.
3. **Company Owner UI (`/app/company-owner/analytics/analytics.api.js`):**
   - Added `getProfileHealth(companyId)` calling `GET /api/v1/company/{companyId}/analytics/profile-health`.
   - Strict 4-file pattern preserved in `/app/company-owner/analytics/` (`analytics.html`, `analytics.css`, `analytics.js`, `analytics.api.js`).
4. **Platform Admin UI (`/app/admin/dashboard/api.js`):**
   - Added `getProfileHealthAnalytics()` calling `GET /api/v1/admin/analytics/profile-health`.

---

## 6. Files Created & Modified

### Backend Files Created
1. `src/main/java/com/hyrrapp/modules/user/dto/analytics/CandidateProfileHealthDto.java`
2. `src/main/java/com/hyrrapp/modules/user/dto/analytics/RecruiterDiscoveryAnalyticsDto.java`
3. `src/main/java/com/hyrrapp/modules/user/dto/analytics/CompanyProfileHealthDto.java`
4. `src/main/java/com/hyrrapp/modules/user/dto/analytics/AdminProfileHealthAnalyticsDto.java`
5. `src/main/java/com/hyrrapp/modules/user/service/ProfileAnalyticsService.java`
6. `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileAnalyticsServiceImpl.java`
7. `src/main/java/com/hyrrapp/modules/user/controller/ProfileAnalyticsController.java`

### Backend Test Files Created
8. `src/test/java/com/hyrrapp/modules/profile/ProfileAnalyticsAndHealthMonitoringTest.java`

### Frontend Files Updated
9. `src/main/resources/static/app/user/dashboard/dashboard.api.js`
10. `src/main/resources/static/app/recruiter/analytics/analytics.api.js`
11. `src/main/resources/static/app/company-owner/analytics/analytics.api.js`
12. `src/main/resources/static/app/admin/dashboard/api.js`
