# Resume Intelligence Module 18 — Repository Audit & Implementation Map
## Existing Job Matching Engine Integration & Explainable Match Scoring

---

### 1. Existing Job Matching System Architecture

#### 1.1 Core Matching Components
- **Service Contract**: `com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService`
  - Defines `evaluateJobCompatibility(UserPrincipal principal, Long jobId)` for candidate self-assessment.
  - Defines `evaluateCandidateForJob(UserPrincipal principal, Long jobId, Long candidateId)` for recruiter evaluation.
  - Defines `getCompatibleJobsForCandidate(UserPrincipal, Pageable)` and `getCompatibleCandidatesForJob(UserPrincipal, Long, Pageable)`.
  - Defines `getJobSkillsGap(UserPrincipal, Long)` for requirement gap analysis.
- **Service Implementation**: `com.hyrrapp.modules.recommendation.service.impl.CandidateJobMatchingServiceImpl`
  - Current scoring evaluates 7 dimensions:
    1. Required Skills Alignment (35% weight)
    2. Preferred Skills Alignment (15% weight)
    3. Experience Alignment (15% weight)
    4. Role & Seniority Alignment (10% weight)
    5. Qualification Alignment (10% weight)
    6. Career Preference Alignment (10% weight)
    7. Location & Work-Arrangement Compatibility (5% weight)
- **Controller**: `com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController`
  - Exposes `/api/v1/recommendations/match/jobs/{jobId}` (and `/api/v1/recommendations/jobs/{jobId}/match`)
  - Exposes `/api/v1/recommendations/match/jobs/{jobId}/skills-gap`
  - Exposes `/api/v1/recommendations/match/jobs`
  - Exposes `/api/v1/recommendations/match/jobs/{jobId}/candidates`
  - Exposes `/api/v1/recommendations/match/jobs/{jobId}/candidates/{candidateId}`
- **Persistence Entity & Repository**:
  - `com.hyrrapp.modules.recommendation.entity.CandidateJobMatch`
  - `com.hyrrapp.modules.recommendation.repository.CandidateJobMatchRepository`
  - Unique constraint on `(candidate_id, job_id)`.
  - Fields: `compatibility_score`, `compatibility_level`, `required_skills_coverage`, `preferred_skills_coverage`, `matched_skills_count`, `missing_skills_count`, `explanation`, `calculated_at`, `updated_at`.
- **Response DTO**:
  - `com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto`
  - Includes score, level, coverage percentages, skill lists, dimension scores, reason codes, and overall explanation.

---

### 2. Available Resume Intelligence Integration Points (Modules 10–17)

1. **Module 10 (Canonical Skill Taxonomy & Aliases)**:
   - `ResumeSkillCanonicalizationService` and `ResumeSkillCanonicalizationRepository` provide canonical skill names, canonical IDs, synonyms, aliases, and match methods.
   - Prevents treating `Java` and `JavaScript`, or `React` and `React Native` as equivalent, while recognizing `k8s` as `kubernetes`.
2. **Module 11 (Employment Timeline, Duration & Experience Intelligence)**:
   - `ResumeEmploymentTimelineService` computes `distinctDurationMonths`, deduplicating overlapping concurrent employments and providing validated career duration.
3. **Module 12 (Resume Quality Assessment)**:
   - `ResumeQualityAssessmentService` flags incomplete sections, low text, or missing employment dates.
4. **Module 13 (Extraction Evidence, Confidence & Data Provenance)**:
   - `ResumeExtractionProvenanceService` tracks exact line provenance, source sections, and deterministic confidence levels for candidate assertions.
5. **Module 14 (Asynchronous Processing Orchestration)**:
   - `ResumeProcessingJobEntity` provides real-time processing status (`RUNNING`, `COMPLETED`, `FAILED`).
6. **Module 15 (Extraction Staging & Review Workflow)**:
   - `ResumeExtractionStagingEntity` enforces candidate review. Only `APPROVED` data should be treated as confirmed candidate information.
7. **Module 16 (Candidate Profile Auto-Enrichment)**:
   - Synchronizes approved resume data into `UserProfile`, `UserSkill`, `UserExperience`, and `UserEducation` with field-level conflict resolution.
8. **Module 17 (Subscription Entitlements & Parsing Quotas)**:
   - Manages resume-parsing quotas. Matching calculations must NOT consume resume parsing quotas.

---

### 3. Gaps in Current Matching Engine

1. **Lack of Granular Requirement-Level Explanation**:
   - Current matching engine lists matched/missing strings without requirement-level metadata (requirement ID, category, evaluation status, candidate evidence, confidence, provenance).
2. **Conflation of Unknown vs Confirmed Non-Match**:
   - Skills or degrees missing from a candidate's profile are currently marked simply as "missing" rather than distinguishing between a confirmed negative and an unstated/unknown requirement.
3. **Pessimistic vs Verified Skill Evidence**:
   - Skills are not mapped through Module 10's canonical taxonomy, leading to potential alias misses.
4. **Experience Overlap Calculations**:
   - Currently, experience tenure is estimated by simple year arithmetic rather than utilizing Module 11's distinct duration algorithm.
5. **Persistence of Match Explanations**:
   - Match results and explanations are calculated on-the-fly and cached in Redis, but `CandidateJobMatch` records in PostgreSQL are not systematically persisted or updated with requirement-level explanation JSON.
6. **UI Explainability Panel**:
   - `job-detail.js` contains a basic compatibility slider and pills, but lacks a detailed, traceable explainability modal/drawer that inspects every dimension, requirement evaluation state, evidence provenance, and data completeness warnings.

---

### 4. Implementation Plan for Module 18

1. **Preserve Existing Matching Engine**:
   - Keep `CandidateJobMatchingService` and `CandidateJobMatchingServiceImpl` as the authoritative engine.
   - Enhance `CandidateJobMatchingServiceImpl` to integrate canonical skills (Module 10), distinct duration (Module 11), evidence provenance (Module 13), and approved staging data (Module 15/16).
2. **Explainable Match Scoring Architecture**:
   - Create domain models and DTOs in package `com.hyrrapp.modules.recommendation.explainability`:
     - `ExplainableMatchResultDto`: Comprehensive match container containing score, rule version (`v18.1.0`), completeness indicator, dimension breakdown, requirement explanations, and data limitations/warnings.
     - `RequirementEvaluationDto`: Explicit status (`MATCHED`, `PARTIALLY_MATCHED`, `UNMET`, `UNKNOWN`, `NOT_APPLICABLE`), canonical requirement name, candidate evidence, confidence level, and rationale.
     - `ExplainableDimensionDto`: Dimension name, applicable weight, earned weight, status, explanation.
   - Create `ExplainableMatchScoringService`:
     - Evaluates explicit job requirements against candidate verified profile and approved resume data.
     - Distinguishes confirmed match, partial match, confirmed unmet, and unknown.
     - Reconciles 100% with the displayed score.
3. **Database & Persistence**:
   - Enhance `CandidateJobMatch` entity to store:
     - `scoring_rule_version` (VARCHAR(32))
     - `data_completeness` (VARCHAR(32))
     - `is_provisional` (BOOLEAN)
     - `explanation_json` (TEXT)
   - Ensure migration script updates `candidate_job_matches` safely.
4. **REST APIs**:
   - Extend `CandidateJobMatchingController`:
     - `GET /api/v1/recommendations/match/jobs/{jobId}/explanation`: Returns full explainable match result for candidate.
     - `GET /api/v1/recommendations/match/jobs/{jobId}/candidates/{candidateId}/explanation`: For authorized recruiters.
     - `POST /api/v1/recommendations/match/jobs/{jobId}/recompute`: Explicit recalculation when source data changes.
5. **Frontend Implementation**:
   - Enhance `job-detail.html`, `job-detail.css`, and `job-detail.js` to render an interactive "View Detailed Match Breakdown" modal / explainability drawer.
   - Create a dedicated explainable matching client & view adhering to the strict 4-file pattern in `frontend/app/user/match-explanation/` (`match-explanation.api.js`, `match-explanation.html`, `match-explanation.css`, `match-explanation.js`).
6. **Automated Verification**:
   - Unit tests for deterministic scoring and explanation consistency.
   - Integration tests with Module 10, 11, 13, 15, 16.
   - Security tests for recruiter authorization and cross-tenant protection.
   - Frontend tests via `node --test`.
   - Cumulative regression tests across Modules 14–17.

