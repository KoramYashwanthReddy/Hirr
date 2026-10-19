# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE API INTEGRATION MAP

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Principal API Architect & Backend Review  
**Date:** October 2026  

---

## 1. Overview & API Conventions

This integration map documents existing related API endpoints in the HirrApp platform and specifies the proposed RESTful API contracts for the Recommendation Engine.

### 1.1 Existing System-Wide API Conventions
All HirrApp REST APIs adhere to standardized envelope structures:
* **Single Resource Envelope:** `ApiResponse<T>`:
  ```json
  {
    "success": true,
    "message": "Operation completed successfully",
    "data": { ... },
    "timestamp": "2026-10-17T00:30:00Z"
  }
  ```
* **Paginated Resource Envelope:** `ApiResponse<PageResponse<T>>`:
  ```json
  {
    "success": true,
    "message": "Items retrieved successfully",
    "data": {
      "content": [ ... ],
      "pageNumber": 0,
      "pageSize": 20,
      "totalElements": 85,
      "totalPages": 5,
      "last": false
    },
    "timestamp": "2026-10-17T00:30:00Z"
  }
  ```
* **Standard Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-Correlation-ID: <UUID>`
  * `Content-Type: application/json`

---

## 2. Existing Endpoints Audit (Current State)

The following existing endpoints were audited in the repository and are actively called by frontend components or integration tests:

| Endpoint | Method | Controller & File Path | Status | Notes & Recommendation Relevance |
| :--- | :---: | :--- | :--- | :--- |
| `/api/v1/network/recommendations/people` | `GET` | [FollowController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java#L327-L342) | **ACTIVE** | Returns people to follow with `recommendationReason` and `matchHighlights`. Uses in-memory filtering. Can be preserved for social follow discovery and backed by the central scoring engine in Phase 2. |
| `/api/v1/network/recommendations/companies` | `GET` | [FollowController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java#L344-L358) | **ACTIVE** | Returns companies to follow based on active hiring count. |
| `/api/jobs` | `GET` | [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java#L29-L52) | **ACTIVE** | General job search endpoint with filters (`query`, `status`, `company`, `location`, `jobType`). Does not personalize or rank based on candidate skills. |
| `/api/jobs/top-companies` | `GET` | [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java#L54-L114) | **ACTIVE** | Returns top companies with synthetic match percentages (`98% MATCH` decaying). Ready for replacement by real algorithmic company recommendations. |
| `/api/jobs/{id}` | `GET` | [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java#L116-L121) | **ACTIVE** | Fetches specific job details. |
| `/api/users/me/job-preferences` | `GET`, `PUT` | [JobPreferenceController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/JobPreferenceController.java) | **ACTIVE** | Primary source for candidate preference modeling (`desiredJobTitles`, `workModes`, `locations`, `salaryMin/Max`). |
| `/api/users/me/job-alerts` | `GET`, `POST`, `PUT`, `DELETE` | [JobAlertController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java) | **ACTIVE** | Configures search alerts; provides implicit interest signals. |
| `/api/recruiter/candidates` | `GET` | *None* (Called by `candidates.api.js`) | **MISSING** | Frontend catches 404/error and renders static mock list. Must be implemented in candidate discovery module. |
| `/api/v1/search` | `GET` | `SearchController.java` | **ACTIVE** | Keyword search across Candidates, Jobs, and Companies. |

---

## 3. Proposed Future Recommendation Endpoints

The dedicated recommendation engine API namespace will be hosted under `/api/v1/recommendations/`.

```mermaid
graph TD
    RecBase["/api/v1/recommendations"]
    RecBase --> Jobs["/jobs (Personalized Jobs)"]
    RecBase --> SimilarJobs["/jobs/similar (Similar Jobs)"]
    RecBase --> Companies["/companies (Recommended Companies)"]
    RecBase --> People["/people (Recommended Connections)"]
    RecBase --> Skills["/skills (Recommended Skills to Learn)"]
    RecBase --> Candidates["/candidates (Recruiter Candidate Discovery)"]
    RecBase --> TalentPools["/talent-pools (Recruiter Talent Pools)"]
    RecBase --> HiringActions["/hiring-actions (Pending Recruiter Tasks)"]
    RecBase --> Interviews["/interviews (Interviewer Preparation)"]
    RecBase --> Preferences["/preferences (Recommendation Controls)"]
    RecBase --> Feedback["/feedback (Dismiss / Like / Feedback)"]
```

### 3.1 Detailed Endpoint Specifications

#### 1. Personalized Job Recommendations
* **Route:** `GET /api/v1/recommendations/jobs`
* **Intended Role:** `USER` (Job Seeker)
* **Authorization:** `@PreAuthorize("hasRole('USER') and !hasAnyRole('ADMIN', 'SUPER_ADMIN')")`
* **Query Parameters:**
  * `page` (default 0), `size` (default 20, max 50)
  * `workMode` (optional: REMOTE, HYBRID, ONSITE)
  * `minSalary` (optional: numeric)
* **Response DTO:** `ApiResponse<PageResponse<JobRecommendationDto>>`
  * `id`, `jobId`, `title`, `companyName`, `companyLogoUrl`, `location`, `workMode`, `employmentType`, `salaryRange`
  * `matchScore` (e.g. 94)
  * `matchHighlights` (e.g. `["Matches 5 verified skills", "Target location: Bengaluru"]`)
  * `explanation` (e.g. `"Strong match for your Software Engineer preferences"`)
  * `isSaved`, `hasApplied`
* **Dependencies:** Module 02 (Contracts), Module 03 (Job Matching Strategy).

#### 2. Similar Job Recommendations
* **Route:** `GET /api/v1/recommendations/jobs/similar`
* **Intended Role:** `USER` (Job Seeker)
* **Query Parameters:** `jobId` (required, Long), `limit` (default 5, max 10)
* **Response DTO:** `ApiResponse<List<SimilarJobDto>>`
* **Dependencies:** Module 04 (Similar Job Strategy).

#### 3. Company Recommendations
* **Route:** `GET /api/v1/recommendations/companies`
* **Intended Role:** `USER` (Job Seeker)
* **Query Parameters:** `page`, `size`
* **Response DTO:** `ApiResponse<PageResponse<CompanyRecommendationDto>>`
  * `companyId`, `companyName`, `logoUrl`, `industry`, `openRolesCount`, `matchReason`
* **Dependencies:** Module 05 (Company Discovery Strategy).

#### 4. Candidate Discovery for Recruiters
* **Route:** `GET /api/v1/recommendations/candidates`
* **Intended Role:** `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`
* **Authorization:** `@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER') and !hasAnyRole('ADMIN', 'SUPER_ADMIN')")`
* **Query Parameters:**
  * `jobId` (optional Long: requisition context)
  * `skills` (optional comma-separated string)
  * `experienceLevel` (optional)
  * `page`, `size`
* **Response DTO:** `ApiResponse<PageResponse<CandidateRecommendationDto>>`
  * `candidateId`, `fullName`, `headline`, `location`, `avatarUrl`, `yearsOfExperience`
  * `verifiedSkills`, `skillMatchScore`, `overallScore`
  * `matchExplanation` (e.g. `"92% Match • Holds 6/7 required skills"`)
  * `currentStatus` (e.g. "Available immediately", "Notice period: 15 days")
* **Dependencies:** Module 06 (Candidate Matching Strategy), Module 07 (Recruiter Multi-Tenant Isolation).

#### 5. Hiring Manager Requisition Recommendations
* **Route:** `GET /api/v1/recommendations/hiring-actions`
* **Intended Role:** `HIRING_MANAGER`, `RECRUITER`, `COMPANY_ADMIN`
* **Response DTO:** `ApiResponse<List<HiringActionRecommendationDto>>`
  * `actionId`, `actionType` (REVIEW_CANDIDATE, SUBMIT_FEEDBACK, RESCHEDULE_INTERVIEW)
  * `urgency` (HIGH, MEDIUM, LOW)
  * `summary`, `deadline`, `deepLinkUrl`
* **Dependencies:** Module 09 (Hiring Action Automation).

#### 6. Interview Preparation Recommendations
* **Route:** `GET /api/v1/recommendations/interviews/preparation`
* **Intended Role:** `INTERVIEWER`
* **Query Parameters:** `interviewId` (required Long)
* **Response DTO:** `ApiResponse<InterviewPreparationRecommendationDto>>`
  * `roundType`, `candidateSkillsToProbe`, `suggestedEvaluationRubric`, `sampleQuestions`
* **Dependencies:** Module 11 (Interview Preparation Engine).

#### 7. Recommendation Feedback & Dismissal
* **Route:** `POST /api/v1/recommendations/feedback`
* **Intended Role:** `USER`, `RECRUITER`, `HIRING_MANAGER`
* **Request Body:**
  ```json
  {
    "category": "JOBS",
    "targetId": 128,
    "action": "DISMISS", // DISMISS, SAVE, APPLY, NOT_INTERESTED
    "reason": "NOT_RELEVANT_LOCATION"
  }
  ```
* **Response DTO:** `ApiResponse<Void>`
* **Dependencies:** Module 15 (Feedback & Negative Signal Modeling).

#### 8. Recommendation Personalization Preferences
* **Route:** `GET /api/v1/recommendations/preferences` & `PUT /api/v1/recommendations/preferences`
* **Intended Role:** `USER`
* **Request/Response Body:**
  ```json
  {
    "discoveryPace": "BALANCED", // EXPLORATORY, BALANCED, STRICT
    "includeRemoteOutsideCountry": false,
    "notifyOnHighConfidenceMatch": true,
    "minMatchScoreThreshold": 75
  }
  ```
* **Dependencies:** Module 13 (User Interest Modeling).

---

## 4. Conflict Analysis & Migration Strategy

1. **Conflict Check with `/api/v1/network/recommendations/**`:**
   * Existing `FollowController` defines `/api/v1/network/recommendations/people` and `.../companies`.
   * *Resolution:* Keep existing endpoints intact to prevent breaking [network.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/network/network.api.js). Have `NetworkDiscoveryServiceImpl` delegate under the hood to the new central Recommendation Orchestrator, ensuring zero regression.
2. **Conflict Check with `/api/jobs/top-companies`:**
   * *Resolution:* Deprecate the synthetic match percentages gracefully and link `/api/jobs/top-companies` directly to the company recommendation strategy.
3. **Resolution of Missing `/api/recruiter/candidates`:**
   * Provide a clean mapping from `/api/recruiter/candidates` to `/api/v1/recommendations/candidates` so that existing recruiter frontend modules immediately receive live database candidate matches.
