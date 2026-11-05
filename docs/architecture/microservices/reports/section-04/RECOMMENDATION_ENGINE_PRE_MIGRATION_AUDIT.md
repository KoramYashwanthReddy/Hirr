# MODULE 37 — PRE-MIGRATION AUDIT: RECOMMENDATION ENGINE & AI CANDIDATE-TO-JOB MATCHING

**Date:** 2026-10-25  
**Architect:** Senior Java Microservices Architect & Enterprise Recommendation Systems Engineer  
**Status:** COMPLETE AUDIT  
**Target Microservice:** `services/hyrrapp-recommendation-service` (Port 8087)  
**Database Isolation:** Autonomous Recommendation Database (`hyrrapp_recommendation_db`)  

---

## 1. Executive Summary

HirrApp's recommendation and candidate-to-job matching capabilities were implemented across several monolithic modules (principally Modules 10, 12, 15, 16, 19, 20, 24, 25, 27, 30, 31, and 38) under package `com.hyrrapp.modules.recommendation`. This audit reviews the existing implementation, identifies all controllers, services, entities, database tables, scoring algorithms, caching policies, event handlers, and frontend integration points, and establishes the migration blueprint for extracting the standalone `hyrrapp-recommendation-service` (Port 8087).

All recommendation entities already adhere to the scalar foreign key convention (`userId`, `candidateId`, `jobId`, `companyId`) with zero cross-domain JPA associations to monolith entities such as `User`, `JobPosting`, or `Company`. This makes the domain cleanly extractable into an independent single-writer microservice.

---

## 2. Inventory of Existing Monolith Components

### 2.1 Domain Entities & Database Tables

| Monolithic Entity | Target Database Table | Primary Responsibility | Scalar Keys Used |
|---|---|---|---|
| `CandidateJobMatch` | `candidate_job_matches` | Stores 7-dimension compatibility evaluation results, scores, levels, skill coverage, and explanations | `candidate_id`, `job_id` |
| `UserSavedJob` | `user_saved_jobs` | Persistent bookmarks / saved job postings by candidate | `user_id`, `job_id` |
| `UserRecommendationPreference` | `user_recommendation_preferences` | User discovery pace, threshold, category exclusions, work arrangements | `user_id` |
| `RecommendationFeedback` | `recommendation_feedback` | Explicit user feedback (INTERESTED, NOT_INTERESTED, DISMISSED, SAVED, APPLIED) | `user_id`, `target_id`, `company_id` |
| `RecommendationImpression` | `recommendation_impressions` | Append-only impression exposure tracking for CTR & freshness ranking | `user_id`, `target_id` |
| `RecommendationActivity` | `recommendation_activities` | Behavioral engagement telemetry (clicks, card expands, applies, saves) | `user_id`, `target_id` |
| `UserLearningObjective` | `user_learning_objectives` | Candidate career growth skill goals, status (PLANNED, IN_PROGRESS, COMPLETED) | `user_id`, `skill_id` |
| `UserInterestProfile` | `user_interest_profiles` | Inferred behavioral intent, confidence, top affinity vectors | `user_id` |
| `UserInterestDimension` | `user_interest_dimensions` | Dimensional weightings and affinity scores per interest category | `user_id` |
| `RecommendationConfig` | `recommendation_configs` | Global and category engine toggles, minimum score thresholds | Global / `category` |
| `RecommendationHistory` | `recommendation_histories` | Snapshot history of recommendations generated for users | `user_id`, `target_id` |
| `RecruiterTask` | `recruiter_tasks` | AI-recommended hiring actions and tasks for recruiters | `company_id`, `recruiter_id`, `job_id` |

### 2.2 Controllers and API Endpoints

| Controller | Base Path | Endpoints & Operations | Auth & Roles |
|---|---|---|---|
| `CandidateJobMatchingController` | `/api/v1/recommendations` | `GET /match/jobs/{jobId}` (Evaluate job compatibility)<br>`GET /match/jobs` (Compatible jobs feed)<br>`GET /match/jobs/{jobId}/candidates` (Compatible talent pool)<br>`GET /match/jobs/{jobId}/candidates/{candidateId}` (Candidate deep-dive) | `USER`, `RECRUITER`, `COMPANY_ADMIN` |
| `RecommendationFeedController` | `/api/v1/recommendations` | `GET /jobs` (Personalized job feed with filters)<br>`POST /jobs/{jobId}/save` (Save job)<br>`DELETE /jobs/{jobId}/save` (Unsave job)<br>`GET /jobs/saved` (Saved jobs collection)<br>`GET /jobs/{jobId}/similar` (Similar jobs)<br>`GET /jobs/{jobId}/alternatives` (Alternative opportunities) | `USER` |
| `RecommendationFeedbackController` | `/api/v1/recommendations/feedback` | `POST /` (Submit feedback)<br>`POST /dismiss` (Dismiss recommendation)<br>`POST /restore` (Restore dismissed)<br>`GET /status/{category}/{targetId}` (Status check)<br>`GET /suppressed` (Suppressed target IDs)<br>`GET /` (Feedback history) | `USER` |
| `RecommendationTrackingController` | `/api/v1/recommendations/tracking` | `POST /impressions` (Single impression)<br>`POST /impressions/batch` (Batch impressions)<br>`POST /activities` (Single activity)<br>`POST /activities/batch` (Batch activities)<br>`GET /activities/my` (User activity stream) | `USER` |
| `RecommendationPreferenceController` | `/api/v1/recommendations/preferences` | `GET /` (Get preferences)<br>`PUT /` (Update preferences)<br>`PATCH /` (Partial update)<br>`DELETE /` (Reset to defaults)<br>`GET /options` (Config options) | `USER` |
| `SkillGapRecommendationController` | `/api/v1/recommendations/skills` | `GET /gap` (Skill gap analysis)<br>`GET /recommendations` (Prioritized recommendations)<br>`GET /objectives` (Get learning objectives)<br>`POST /objectives` (Create learning objective)<br>`PUT /objectives/{id}` (Update objective)<br>`DELETE /objectives/{id}` (Delete objective) | `USER` |
| `UserInterestProfileController` | `/api/v1/recommendations/profile` | `GET /me` (Effective interest profile)<br>`GET /intent` (Behavioral intent summary)<br>`POST /refresh` (Rebuild interest profile) | `USER` |
| `CareerIntelligenceController` | `/api/v1/recommendations/career-intelligence` | `GET /me` (Career intelligence summary)<br>`GET /skills` (Candidate recorded skills) | `USER` |
| `InternalRecommendationController` *(New)* | `/internal/v1/recommendations` | `POST /match/evaluate` (S2S compatibility calculation)<br>`GET /match/{candidateId}/{jobId}` (S2S match score check) | `INTERNAL_SERVICE` |

---

## 3. Candidate-to-Job Matching Engine Analysis

The candidate-to-job matching algorithm evaluates compatibility across **7 deterministic, explainable dimensions**:

1. **Required Skill Alignment (35% weight):**
   - Compares candidate skills against job required skills.
   - Verified / proficient skills receive 100% credit (1.0).
   - Unverified beginner or adjacent skills receive 50% credit (0.5).
   - Score: $\text{ratio} \times 35.0$.

2. **Preferred Skill Alignment (15% weight):**
   - Compares candidate skills against job preferred skills.
   - Direct or complementary match receives credit.
   - Score: $\text{ratio} \times 15.0$.

3. **Experience Alignment (15% weight):**
   - Evaluates candidate cumulative tenure (years) against job seniority level (ENTRY, MID, SENIOR, LEAD, EXECUTIVE).
   - Bounded score: $\text{ratio} \times 15.0$.

4. **Role & Seniority Alignment (10% weight):**
   - Evaluates candidate current headline, target roles, and career goals against job title.
   - Bounded score: $\text{ratio} \times 10.0$.

5. **Qualification Alignment (10% weight):**
   - Evaluates academic degrees and graduation fields against job educational expectations.
   - Bounded score: $\text{ratio} \times 10.0$.

6. **Career Preference Alignment (10% weight):**
   - Evaluates job employment type (FULL_TIME, CONTRACT, INTERNSHIP) and industry against candidate preferences.
   - Bounded score: $\text{ratio} \times 10.0$.

7. **Location & Work-Arrangement Compatibility (5% weight):**
   - Evaluates Remote, Hybrid, or On-site compatibility and geographic preference match.
   - Bounded score: $\text{ratio} \times 5.0$.

**Total Compatibility Score:**
$$\text{Score} = S_{\text{req}} + S_{\text{pref}} + S_{\text{exp}} + S_{\text{role}} + S_{\text{qual}} + S_{\text{prefFit}} + S_{\text{loc}} \in [0.0, 100.0]$$

**Compatibility Levels:**
- $\ge 85.0$: `EXCELLENT_MATCH`
- $\ge 70.0$: `STRONG_MATCH`
- $\ge 55.0$: `MODERATE_MATCH`
- $< 55.0$: `DEVELOPING_FIT`

---

## 4. Cross-Domain Couplings to Sever

In the monolith, `CandidateJobMatchingServiceImpl` directly autowired:
- `JobPostingRepository` (superadmin/jobs domain)
- `UserRepository` (auth domain)
- `UserProfileRepository` (user/profile domain)
- `UserSkillRepository` (user domain)
- `UserExperienceRepository` (user domain)
- `UserEducationRepository` (user domain)
- `UserJobPreferenceRepository` (user domain)
- `JobApplicationRepository` (application domain)

In `services/hyrrapp-recommendation-service`:
- **Database Boundary:** Recommendation Engine will NOT connect to or query jobs, user, or profile tables directly.
- **Model Decoupling:**
  - In-memory representations of Job Requirements (`JobPostingCandidateView`) and Candidate Qualifications (`CandidateQualificationView`).
  - Event-driven cache/projection updates on `JobPostingPublishedEvent`, `JobPostingClosedEvent`, and `ProfileUpdatedEvent`.
  - Client interface abstractions (`ProfileClient`, `JobsClient`, `ApplicationClient`) with fallback resilience for standalone microservice execution.

---

## 5. Security and Multi-Tenant Privacy Constraints

1. **Authentication:**
   - Stateless JWT parsing via `RecommendationJwtAuthenticationFilter` and `RecommendationJwtTokenProvider`.
   - Forwarded Gateway headers (`X-User-Id`, `X-User-Email`, `X-User-Role`, `X-Company-Id`).
2. **Authorization & RBAC:**
   - Candidate job feeds and self-match assessments are restricted to non-admin candidates (`ROLE_USER`).
   - Recruiter candidate discovery (`/match/jobs/{jobId}/candidates`) is restricted to recruiters and hiring managers belonging to the owning company (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`).
3. **Candidate Visibility & Privacy:**
   - If candidate profile visibility is set to `PRIVATE` or public visibility is disabled, candidate MUST NOT be exposed in recruiter discovery pools.
4. **Inter-Service Security:**
   - `InternalRecommendationAuthFilter` enforcing `X-Internal-Service-Key` and `X-Caller-Service`.

---

## 6. Audit Verdict and Next Steps

The audit confirms that all recommendation business rules, entities, and endpoints are well-defined and ready for migration.

Proceed immediately to **Phase 2 — Establish the Service Boundary** by generating `services/hyrrapp-recommendation-service`.
