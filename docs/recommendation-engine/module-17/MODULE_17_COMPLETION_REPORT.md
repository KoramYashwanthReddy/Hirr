# MODULE 17: PERSONALIZED CANDIDATE DISCOVERY & RECOMMENDATION ENGINE
## Architectural Completion & Verification Report

**Module**: Module 17 — Personalized Candidate Discovery & Recommendation Engine  
**Owning Phase**: Phase 4 — Recruiter Talent Discovery & Requisition Matching  
**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Next Module**: **Module 18 — Similar Candidate & Talent Pool Recommendations**  

---

## 1. Executive Summary

Module 17 of the HirrApp Recommendation Engine implements a production-grade, highly secure, explainable, and personalized **Candidate Discovery & Recommendation Engine**. Designed for authorized recruiters, hiring managers, company administrators, and company owners, the engine discovers, filters, ranks, and surfaces relevant candidates for active job requisitions directly within the recruiter workspace.

### Core Architectural Principles Adhered To

1. **Foundational Reuse of Module 16 Compatibility Engine**:
   Module 17 strictly reuses the canonical 7-dimension candidate-to-job matching engine established in Module 16 (`CandidateJobMatchingService.evaluateCandidateForJob`). No duplicate or divergent scoring formula was created.
2. **Multi-Tenant Server-Side Authorization**:
   Recruiters cannot discover candidates for jobs outside their authorized employer organizations. Company context is strictly resolved from authenticated `CompanyMember` server-side relationships; client-supplied company and recruiter identifiers are never trusted.
3. **Candidate Privacy & Eligibility Governance**:
   Candidates who have set their profile visibility to private (`publicVisibility == false`), deactivated accounts, or accounts belonging to administrative roles (`Role.ADMIN`, `Role.SUPER_ADMIN`) are strictly excluded from candidate discovery talent pools.
4. **Recruiter Dismissal & Suppression Integration**:
   Recruiters can dismiss candidate recommendations. Dismissals are recorded in the canonical `recommendation_feedback` table (`category = CANDIDATES`, `feedbackType = DISMISS`) and automatically suppress dismissed candidates from subsequent discovery requests.
5. **Deterministic Ranking & Bounded Pagination**:
   Candidate ranking is fully deterministic for equivalent inputs, supporting sorting by compatibility, experience, recent additions, or name, with a secondary tie-breaker on candidate ID.
6. **Zero Fake Data Policy**:
   All candidate cards, compatibility match scores, verified skills, and match explanations are derived strictly from active application data, with zero hardcoded or randomized mock feeds.

---

## 2. Multi-Factor Candidate Discovery Engine

The discovery engine supports comprehensive, multi-dimensional search and filtering:

| Dimension / Filter | Parameter | Mechanism & Validation |
| :--- | :--- | :--- |
| **Requisition Context** | `jobId` | Target job posting ID. Validates recruiter company membership before evaluating candidates. Fallback to primary company active jobs if omitted. |
| **Skill Filter** | `skills` | List of required/filter skills. Matches candidate verified and matched skills (case-insensitive). |
| **Career Experience** | `minExperience`, `maxExperience` | Bounded range filter against candidate verified career tenure in years. |
| **Location Matching** | `location` | Geographic location filter against candidate profile city, state, or country. |
| **Work Arrangement** | `workMode` | Matches candidate preferred work modes (Remote, Hybrid, Onsite) and profile headline. |
| **Compatibility Score** | `minScore` | Minimum compatibility score threshold (0.0 to 100.0%). |
| **Compatibility Tier** | `compatibilityLevel` | Tier filter: `EXCELLENT_MATCH` (85%+), `STRONG_MATCH` (70%+), `MODERATE_MATCH` (55%+), `DEVELOPING_FIT`. |
| **Application Status** | `hasApplied` | Distinguishes candidates who have submitted a job application from uncontacted discovered talent. |
| **Keyword Search** | `query` | Substring search across candidate full name, professional headline, skills, and location. |
| **Deterministic Sorting**| `sortBy`, `sortDirection` | `COMPATIBILITY`, `EXPERIENCE`, `RECENT`, `NAME` (ASC/DESC) with candidate ID tie-breaker. |

---

## 3. Security, Authorization & Tenant Isolation

* **Talent Acquisition Role Gate**: `RecommendationSecurityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, principal)` ensures only `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, and `COMPANY_OWNER` can access candidate discovery.
* **Company Recruiter Authorization**: `RecommendationSecurityValidator.assertCompanyRecruiterAccess(principal, companyId)` validates that the authenticated recruiter holds an active membership with one of the authorized company roles for the target company.
* **Administrative Account Exclusion**: Administrators (`Role.ADMIN`, `Role.SUPER_ADMIN`) are barred from candidate recommendation pools to prevent credential and administrative profile leakage.
* **Private Profile Protection**: Candidates with `publicVisibility == false` are filtered out during candidate pool loading.
* **Dismissal Feedback Integration**: Dismissals are saved via `RecommendationFeedback` and immediately excluded from queries via `feedbackRepository.findActiveSuppressedTargetIds`.

---

## 4. Redis Caching & Invalidation Architecture

* **Cache Key Structure**:
  `hirr:rec:cand:disc:c:{companyId}:r:{recruiterId}:j:{jobId}:p{page}:s{size}:{filterHash}`
* **Filter Hash**: SHA-256 hash of normalized filter dimensions (job ID, sorted skills, experience bounds, location, work mode, min score, application status, sorting criteria).
* **TTL**: 3600 seconds (60 minutes).
* **Invalidation Service**:
  - `CacheInvalidationService.invalidateCandidateDiscovery(companyId)`: deletes keys matching pattern `hirr:rec:cand:disc:c:{companyId}:*` and flushes Spring Cache `hirr_recommendations`.
  - Triggered automatically on recruiter candidate dismissal (`POST /dismiss`) and undo dismissal (`DELETE /dismiss`).

---

## 5. REST API Specifications

All endpoints are hosted under `@RequestMapping("/api/v1/recommendations/candidates")`:

### 1. `GET /api/v1/recommendations/candidates`
* **Description**: Returns paginated candidate recommendations matching job requirements and discovery filters.
* **Query Params**: `jobId`, `skills`, `minExperience`, `maxExperience`, `location`, `workMode`, `minScore`, `compatibilityLevel`, `hasApplied`, `query`, `sortBy`, `sortDirection`, `page`, `size`.
* **Response**: `ApiResponse<PageResponse<CandidateRecommendationDto>>`.

### 2. `GET /api/v1/recommendations/candidates/context`
* **Description**: Returns recruiter's active company details and selectable active job requisitions for UI dropdown population.
* **Response**: `ApiResponse<CandidateDiscoveryContextDto>`.

### 3. `GET /api/v1/recommendations/candidates/{candidateId}`
* **Description**: Returns in-depth compatibility and profile breakdown for a specific candidate.
* **Query Params**: `jobId` (optional).
* **Response**: `ApiResponse<CandidateRecommendationDto>`.

### 4. `POST /api/v1/recommendations/candidates/{candidateId}/dismiss`
* **Description**: Dismisses a candidate recommendation from future discovery feeds for this recruiter.
* **Request Body**: `CandidateDismissalRequest` (`reason`, `jobId`, `notes`).
* **Response**: `ApiResponse<Void>`.

### 5. `DELETE /api/v1/recommendations/candidates/{candidateId}/dismiss`
* **Description**: Reverts a prior candidate recommendation dismissal.
* **Response**: `ApiResponse<Void>`.

---

## 6. Recruiter Workspace Frontend Integration

* **Location**: `src/main/resources/static/app/recruiter/candidates/`
* **Files Updated**:
  1. `candidates.html`: Upgraded with page title **Recommended Candidates**, company badge (`#rc-company-badge`), requisition selector (`#rc-job-selector`), candidate count, rich toolbar (search, location, work arrangement, experience, score tier, application status, sort order), responsive table, pagination bar, and notification toast container.
  2. `candidates.css`: Responsive styling for score pills (excellent, strong, moderate, developing), verified & matched skill chips, missing skill tags, explanation quote cards, dismiss buttons, pagination controls, and undo toast animations.
  3. `candidates.api.js`: Complete client integrating with `/api/v1/recommendations/candidates` endpoints (`getDiscoveryContext`, `discoverCandidates`, `getCandidateDetail`, `dismissCandidate`, `undoDismissCandidate`) with zero fallback mocks or fake data.
  4. `candidates.js`: Live data fetching, debounced search (300ms), dynamic filter change listeners, candidate card rendering, status indicators ("Applied" vs "Discovered"), and dismissal with interactive Undo toast.

---

## 7. Verification & Automated Test Results

### Java Test Execution
* Command: `.\mvnw.cmd test -Dtest="CandidateDiscoveryServiceTest,CandidateDiscoveryControllerTest,CandidateJobMatchingServiceTest,CandidateJobMatchingControllerTest"`
* **Result**: **23/23 tests passed** with **0 failures, 0 errors** (BUILD SUCCESS).
* Full Recommendation Regression: `.\mvnw.cmd test -Dtest="com.hyrrapp.modules.recommendation.**.*Test"`
* **Result**: **280/280 tests passed** with **0 failures, 0 errors** (BUILD SUCCESS).

### JavaScript Test Execution
* Command: `node --test src/test/javascript/candidate-discovery.test.mjs`
* **Result**: **7/7 tests passed** with **0 failures**.
* Full Frontend JS Regression: `node --test src/test/javascript/*.test.mjs`
* **Result**: **172/172 tests passed** with **0 failures**.

---

## 8. Files Created and Modified

### Created Files
* `src/main/java/com/hyrrapp/modules/recommendation/dto/request/CandidateDiscoveryFilterRequest.java`
* `src/main/java/com/hyrrapp/modules/recommendation/dto/request/CandidateDismissalRequest.java`
* `src/main/java/com/hyrrapp/modules/recommendation/dto/response/CandidateDiscoveryContextDto.java`
* `src/main/java/com/hyrrapp/modules/recommendation/service/CandidateDiscoveryService.java`
* `src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateDiscoveryServiceImpl.java`
* `src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java`
* `src/test/java/com/hyrrapp/modules/recommendation/CandidateDiscoveryServiceTest.java`
* `src/test/java/com/hyrrapp/modules/recommendation/CandidateDiscoveryControllerTest.java`
* `src/test/javascript/candidate-discovery.test.mjs`
* `docs/recommendation-engine/module-17/MODULE_17_EXECUTION_STATUS.md`
* `docs/recommendation-engine/module-17/MODULE_17_COMPLETION_REPORT.md`

### Modified Files
* `src/main/java/com/hyrrapp/config/redis/RedisKeyService.java`
* `src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java`
* `src/main/java/com/hyrrapp/modules/recommendation/security/RecommendationSecurityValidator.java`
* `src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java`
* `src/test/java/com/hyrrapp/modules/recommendation/CandidateJobMatchingControllerTest.java`
* `src/main/resources/static/app/recruiter/candidates/candidates.html`
* `src/main/resources/static/app/recruiter/candidates/candidates.css`
* `src/main/resources/static/app/recruiter/candidates/candidates.api.js`
* `src/main/resources/static/app/recruiter/candidates/candidates.js`

---

## 9. Conclusion & Next Roadmap Step

Module 17 is **100% COMPLETE & VERIFIED**. All requirements have been fulfilled directly within the existing HirrApp repository with zero regressions across the codebase.

* **Next Module Verified Against Roadmap**:
  **Module 18 — Similar Candidate & Talent Pool Recommendations**
