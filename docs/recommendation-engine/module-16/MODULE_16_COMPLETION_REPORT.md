# MODULE 16: CANDIDATE-TO-JOB MATCHING & COMPATIBILITY SCORING ENGINE
## Architectural Completion & Verification Report

**Module**: Module 16 — Candidate-to-Job Matching & Compatibility Scoring Engine  
**Owning Phase**: Phase 4 — Recruiter Talent Discovery & Requisition Matching  
**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Next Module**: **Module 17 — Recruiter Candidate Discovery API**  

---

## 1. Executive Summary

Module 16 of the HirrApp Recommendation Engine delivers a production-grade, deterministic, and explainable **Candidate-to-Job Matching & Compatibility Scoring Engine**. Operating across both candidate-facing self-assessment and recruiter-facing talent discovery, the engine evaluates how a candidate's verified background, skills, qualifications, experience, and career preferences align with a job posting's real requirements.

Crucially, the scoring engine adheres to strict fairness and transparency principles:
1. **Decision Support, Not Automated Decisions**: Compatibility scores are decision-support signals and are explicitly not presented as guarantees of employability or hiring success.
2. **Missing-Data Fairness**: Incomplete candidate profiles receive non-punitive neutral baseline assessments rather than deceptive zero-scores.
3. **Explicit Data State Distinction**: The engine clearly distinguishes confirmed evidence, user-declared skills, and missing information.
4. **Multi-Tenant Isolation**: Recruiters can only evaluate candidates against jobs belonging to their authorized employer tenant.
5. **Administrative Feed Exclusion**: Administrative accounts (`ADMIN`, `SUPER_ADMIN`) are strictly barred from candidate recommendation pools.

---

## 2. 7-Dimension Deterministic Scoring Model

The compatibility scoring engine evaluates seven normalized dimensions (totaling 100.0%):

| Dimension | Weight | Evaluation Logic |
| :--- | :---: | :--- |
| **Required Skills Alignment** | **35%** | Evaluates mandatory job requirements against canonical user skills. Distinguishes verified vs declared proficiency and recognizes complementary adjacent skills (e.g., Java for Spring Boot, Docker for Kubernetes). |
| **Preferred Skills Alignment** | **15%** | Evaluates secondary/preferred technologies. Missing preferred skills do not disqualify an otherwise strong candidate. |
| **Experience Alignment** | **15%** | Compares verified career tenure against the requisition's stated seniority expectations (Junior, Mid, Senior, Lead). Incomplete employment dates are handled non-punitively. |
| **Role & Seniority Alignment** | **10%** | Compares candidate headline, current role, desired job titles, and career goals with job title and department. |
| **Qualification Alignment** | **10%** | Evaluates degree and field of study alignment with engineering/domain requisitions. Missing education records receive a neutral 70% baseline rather than zero. |
| **Career Preference Alignment** | **10%** | Matches job category, department, and employment type (Full-time, Contract, Part-time) against candidate explicit preferences. |
| **Location & Work-Arrangement** | **5%** | Evaluates remote, hybrid, and on-site alignment against candidate preferred locations without invasive geolocation tracking. |

### Compatibility Level Thresholds

* `EXCELLENT_MATCH`: Overall score $\ge$ 80.0%
* `STRONG_MATCH`: Overall score 70.0% – 79.9%
* `MODERATE_MATCH`: Overall score 50.0% – 69.9%
* `DEVELOPING_FIT`: Overall score $<$ 50.0%
* `INSUFFICIENT_DATA`: Inactive, closed, or draft job postings

---

## 3. Database & Persistence Architecture

* **PostgreSQL Migration**: `src/main/resources/db/manual/V53_1__candidate_job_matches.sql`
* **Table Created**: `candidate_job_matches`
  - `id`: BIGSERIAL PRIMARY KEY
  - `candidate_id`: BIGINT NOT NULL (FK to `users.id`)
  - `job_id`: BIGINT NOT NULL (FK to `job_postings.id`)
  - `compatibility_score`: NUMERIC(5, 2) NOT NULL
  - `compatibility_level`: VARCHAR(30) NOT NULL
  - `required_skills_coverage`: NUMERIC(5, 2)
  - `preferred_skills_coverage`: NUMERIC(5, 2)
  - `matched_required_skills`: TEXT (JSON array)
  - `missing_required_skills`: TEXT (JSON array)
  - `matched_preferred_skills`: TEXT (JSON array)
  - `missing_preferred_skills`: TEXT (JSON array)
  - `experience_alignment`: VARCHAR(255)
  - `qualification_alignment`: VARCHAR(255)
  - `preference_alignment`: VARCHAR(255)
  - `location_compatibility`: VARCHAR(255)
  - `overall_explanation`: TEXT
  - `calculated_at`, `created_at`, `updated_at`: TIMESTAMP NOT NULL
* **Constraints & Indexes**:
  - `uk_candidate_job_matches`: Unique constraint on `(candidate_id, job_id)`.
  - `idx_cjm_candidate_score`: Index on `(candidate_id, compatibility_score DESC)` for candidate feeds.
  - `idx_cjm_job_score`: Index on `(job_id, compatibility_score DESC)` for recruiter requisition discovery.

---

## 4. Redis Caching & Invalidation Architecture

* **Cache Key Contract**: `hirr:rec:match:u:{userId}:j:{jobId}` via `RedisKeyService.getCandidateJobCompatibilityKey(userId, jobId)`
* **TTL Policy**: 3600 seconds (60 minutes).
* **Failure Fallback**: Direct pass-through to database evaluation if Redis is temporarily unreachable.
* **Invalidation Service**: `CacheInvalidationService.invalidateCandidateJobMatch(userId, jobId)` automatically cleans matching caches upon candidate skill updates or job requirement edits.

---

## 5. API Endpoints Verified

All endpoints implemented in `com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController`:

| Method | Endpoint | Authorization | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/recommendations/match/jobs/{jobId}` | `USER` | Candidate self-assessment for target job posting |
| `GET` | `/api/v1/recommendations/match/jobs` | `USER` | Paginated feed of active jobs ranked by compatibility score |
| `GET` | `/api/v1/recommendations/match/jobs/{jobId}/candidates` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Ranked candidate talent pool discovery for requisition |
| `GET` | `/api/v1/recommendations/match/jobs/{jobId}/candidates/{candidateId}` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Detailed breakdown of specific candidate compatibility |
| `GET` | `/api/v1/recommendations/candidates?jobId={jobId}` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Unified recruiter candidate discovery route |

---

## 6. Frontend Integration

1. **Job Detail Page (`/app/user/job-detail/`)**:
   - `job-detail.api.js`: Added `jobDetailApi.getJobCompatibility(jobId)`.
   - `job-detail.js`: Dynamically loads match assessment on Card 2, rendering compatibility slider fill, match percentage badge, verified matched skill chips, missing skills chips, and natural language match explanation.
2. **Recruiter Candidates Directory (`/app/recruiter/candidates/`)**:
   - `candidates.api.js`: Transparently routes to `/api/v1/recommendations/match/jobs/{jobId}/candidates` when `jobId` is passed in query parameters.
   - `candidates.js`: Displays color-coded match badge (`XX% Match`) beside candidate names when compatibility scores are returned.

---

## 7. Verification & Test Evidence

* **Module 16 Service Unit Tests**: `CandidateJobMatchingServiceTest.java` (5/5 passed)
  - Full dimension match producing `EXCELLENT_MATCH`
  - Missing skill identification & gap logging
  - Inactive job yielding `INSUFFICIENT_DATA` response state
  - Recruiter cross-company access rejection (`AccessDeniedException`)
  - Strict exclusion of `Role.ADMIN` and private candidate profiles
* **Module 16 Controller MockMvc Tests**: `CandidateJobMatchingControllerTest.java` (5/5 passed)
  - All 5 REST endpoints verified with parameter validation and DTO response mapping.
* **Automated Frontend Unit Tests**: `candidate-job-matching.test.mjs` (6/6 passed)
  - API query formatting, error handling, level classification, and token inclusion.
* **Full Recommendation Engine Regression Suite**:
  - `com.hyrrapp.modules.recommendation.**.*Test`: **267 tests run, 0 failures, 0 errors**.
* **Full JavaScript Test Suite**:
  - `node --test src/test/javascript/*.test.mjs`: **165 tests run, 0 failures**.

---

## 8. Next Module Verification

According to the authoritative roadmap in `docs/recommendation-engine/module-01/MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md`:
* **Phase 4: Recruiter Talent Discovery & Requisition Matching**
* **Next Module**: **Module 17 — Recruiter Candidate Discovery API**
