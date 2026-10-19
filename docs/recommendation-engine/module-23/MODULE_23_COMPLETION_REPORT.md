# MODULE 23: RECOMMENDATION EXPLAINABILITY & MATCH REASON ENGINE
## Final Implementation and Completion Report

**Module Identifier**: Module 23 — Recommendation Explainability & Match Reason Engine  
**Execution Phase**: Phase 5 — Advanced Ranking, Explanations & Feedback Loops  
**Implementation Date**: October 17, 2026  
**Module Status**: **COMPLETE & PRODUCTION-VERIFIED (100%)**  
**Next Module**: **Module 24 — Recommendation Controls & Personalization Settings**

---

## 1. Executive Summary

Module 23 introduces an enterprise-grade, evidence-grounded **Recommendation Explainability & Match Reason Engine** directly into the HirrApp recruitment and career management platform.

Rather than relying on opaque heuristics or fabricating linear percentage breakdowns, the Module 23 engine answers **"Why am I seeing this recommendation?"** with verifiable factual evidence derived from user profiles, job requirements, candidate attributes, company data, and workflow state across nine distinct recommendation surfaces:
- **Jobs & Similar Jobs** (`JOBS`, `SIMILAR_JOBS`)
- **Candidate Discovery & Talent Pools** (`CANDIDATES`)
- **Candidate-to-Job Matching** (`CandidateJobMatchingService`)
- **Companies** (`COMPANIES`)
- **People & Recruiters** (`PEOPLE`)
- **Skills & Career Intelligence** (`SKILLS`, `CAREER_GROWTH`)
- **Recruiter Productivity Actions** (`HIRING_ACTIONS`)
- **Interview Preparation** (`INTERVIEW_PREPARATION`)

The system enforces a strict **Fairness Invariant**: missing profile attributes are classified as `UNVERIFIED` and are strictly barred from being penalized as incompetence. Explanations never utilize or infer protected personal demographic characteristics.

---

## 2. Authoritative Roadmap & Numbering Verification

- **Authoritative Prompt**: Module 23 is designated as **Recommendation Explainability & Match Reason Engine**.
- **Historical Roadmap Reconciled**: In early roadmap outlines (`MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md`), Module 22 was titled *Natural Language Recommendation Explainer Engine* and Module 23 was *Recommendation Feedback & Negative Signal Engine*. Because user feedback and negative signals were implemented in Module 10 (*Recommendation Feedback, Dismissals & Personalization Controls*), Module 22 implemented *Recommendation Diversity, Freshness & Duplicate Suppression*, and Module 23 implements *Recommendation Explainability & Match Reason Engine*.
- **Next Module**: **Module 24 — Recommendation Controls & Personalization Settings**.

---

## 3. Existing Recommendation Engines Inspected & Reused

Module 23 does not duplicate scoring logic or establish conflicting score pipelines. Instead, it reuses and interlocks with existing modules:
1. **Module 11 / 15**: `PersonalizedJobRecommendationEngine` and `JobRepository` — source for job skills, experience levels, and location modes.
2. **Module 16**: `CandidateJobMatchingService` — authoritative match scores, required vs preferred skills breakdown, and qualification alignment.
3. **Module 17 / 18**: `CandidateDiscoveryService` and `SimilarCandidateService` — candidate profiles, verified skills, and role domain.
4. **Module 12 / 13 / 14**: `CompanyRecommendationService` and `CompanyRepository` — industry, location, verified company status.
5. **Module 19**: `HiringActionRecommendationService` — recruiter SLAs, unreviewed application counts, pending tasks.
6. **Module 20**: `InterviewPrepRecommendationService` — scheduled interview milestones, checklist status, feedback evaluation forms.
7. **Module 21**: `UnifiedRecommendationRankingService` — score normalization, unified ranking metadata, confidence calibration.
8. **Module 22**: `RecommendationDiversityFreshnessService` — suppression status and freshness boost integration.
9. **Relationship & Block Infrastructure**: `FollowRepository` and `BlockRepository` — bidirectional relationship validation and graph isolation.

---

## 4. Recommendation Types with Verified Explanations

| Recommendation Type | Primary Explanation Factors | Evidence Grounding |
|---|---|---|
| **Jobs (`JOBS` / `SIMILAR_JOBS`)** | `SKILL_ALIGNMENT`, `LOCATION_PREFERENCE`, `EXPERIENCE_ALIGNMENT`, `EMPLOYMENT_TYPE` | Candidate skills vs required skills, preferred work mode vs job location, years of experience |
| **Candidates (`CANDIDATES`)** | `SKILL_ALIGNMENT`, `ROLE_AND_DOMAIN`, `CAREER_TRAJECTORY` | Candidate profile skills, candidate title, stated target role |
| **Candidate-Job Match** | Required skills, preferred skills, experience alignment, unverified items | Direct output from `CandidateJobMatchingService` |
| **Companies (`COMPANIES`)** | `COMPANY_AFFINITY`, `LOCATION_PREFERENCE`, `ROLE_AND_DOMAIN` | Company industry, verified enterprise badge, active openings |
| **People (`PEOPLE`)** | `SOCIAL_GRAPH`, `SKILL_ALIGNMENT`, `ROLE_AND_DOMAIN` | Shared verified skills, shared company, role domain |
| **Skills (`SKILLS` / `CAREER_GROWTH`)** | `CAREER_TRAJECTORY`, `SKILL_ALIGNMENT` | High-demand skills missing in user domain, career gap bridge |
| **Hiring Actions (`HIRING_ACTIONS`)** | `WORKFLOW_URGENCY` | Number of applications awaiting review, SLA overdue hours/days |
| **Interview Prep (`INTERVIEW_PREPARATION`)**| `WORKFLOW_URGENCY` | Upcoming interview countdown, incomplete prep checklist, pending feedback |

---

## 5. Explanation Architecture & Contract Design

### Enums & Models
1. **`ExplanationFactorCategory`**:
   - `SKILL_ALIGNMENT`
   - `LOCATION_PREFERENCE`
   - `EXPERIENCE_ALIGNMENT`
   - `ROLE_AND_DOMAIN`
   - `EMPLOYMENT_TYPE`
   - `COMPANY_AFFINITY`
   - `SOCIAL_GRAPH`
   - `CAREER_TRAJECTORY`
   - `WORKFLOW_URGENCY`
   - `TEMPORAL_FRESHNESS`
2. **`FactorStatus`**:
   - `MATCHED`: Directly corroborated by candidate/entity records.
   - `NOT_MATCHED`: Explicitly disconfirmed by criteria.
   - `UNVERIFIED`: Information missing from profile; strictly not penalized.
   - `NOT_APPLICABLE`: Factor does not apply to this recommendation category.

### Data Transfer Objects
- **`ExplanationFactorDto`**: factor name, category, status, weightContribution, evidence, missingOrUnverifiedNotes.
- **`RecommendationExplanationDto`**: recommendationId, targetId, category, headline, detailedSummary, factors list, confidenceScore, generatedAt, algorithmVersion (`v23.1-explainability`).
- **`MatchReasonRequest`**: candidateId, jobId, includeUnverified.
- **`MatchReasonDetailDto`**: candidate-to-job compatibility breakdown with matched/unverified skills and overall score.

---

## 6. Score Consistency and Factor Contribution Behavior

- **No Artificial Percentages**: Explanations do not display fabricated weight breakdowns (e.g. "skills 40%, location 30%") unless such weights are explicitly exposed by the source scoring engine.
- **Score Grounding**: The explanation's `confidenceScore` directly mirrors the normalized score computed by Module 21 or the compatibility score calculated by Module 16.
- **Auditable Logic**: Factor contributions are qualitative when heuristic and proportional only when mathematical weights are specified in the engine configuration.

---

## 7. APIs Created or Extended

| Method | Endpoint | Description | Authorization |
|---|---|---|---|
| `GET` | `/api/v1/recommendations/explain` | Retrieve single recommendation explanation | Authenticated user (`targetId`, `category`) |
| `POST` | `/api/v1/recommendations/explain/evaluate` | Batch explanation generation for recommendation feed items | Authenticated user (`candidates` list) |
| `POST` | `/api/v1/recommendations/explain/candidate-match` | Detailed candidate-to-job match explanation | Recruiter / Hiring Manager / Company Admin |
| `GET` | `/api/v1/recommendations/explain/factors` | Retrieve all supported explanation factor categories | Authenticated user |
| `POST` | `/api/v1/recommendations/explain/cache/clear` | Evict cached explanations | Tenant-isolated / Company Admin |

---

## 8. Frontend Integration

1. **`recommendation-explain.js`**:
   - Accessible modal dialog component (`RecommendationExplainModal`).
   - WAI-ARIA compliant (`role="dialog"`, `aria-modal="true"`, `aria-labelledby`, focus trapping, escape key support).
   - Renders evidence badges, factor status colors, verified match evidence, and fairness unverified notes.
   - Connects triggers via `[data-explain-target-id]` and `[data-explain-category]`.
2. **`recommendations.css`**:
   - Modern glassmorphism dialog styling, responsive layout, dark/light theme harmony, animated status indicators.

---

## 9. Security, Privacy & Fairness Checks

1. **Candidate Profile Privacy**:
   - If candidate profile has `publicVisibility == false` or `recruiterSignal == false`, unauthorized callers receive `AccessDeniedException` (HTTP 403 Forbidden).
2. **Bidirectional Block Enforcement**:
   - `BlockRepository.isBlockedBidirectional(...)` is checked before generating explanations for people or candidates.
3. **Multi-Tenant Isolation**:
   - Explanations for recruiter actions or candidate-job matching are strictly partitioned by `companyId`.
4. **Protected Demographic Attributes**:
   - Age, gender, ethnicity, religion, marital status, and sexual orientation are strictly prohibited from factor analysis and response models.
5. **Fairness Invariant**:
   - Missing profile data maps to `FactorStatus.UNVERIFIED` with the note: *"Not specified in candidate profile; candidate is not penalized as unqualified"*.

---

## 10. Redis Caching & Invalidation

- **Cache Key Format**: `rec:explain:{userId}:{category}:{targetId}`
- **TTL**: 1800 seconds (30 minutes).
- **Cache Invalidation**:
  - `CacheInvalidationService.invalidateExplanationCache(targetId, category)` cleanses explanation keys upon profile edits, job updates, application status transitions, or recruiter task completions.

---

## 11. Files Created and Modified

### Backend (Java):
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/model/ExplanationFactorCategory.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/model/FactorStatus.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/dto/ExplanationFactorDto.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/dto/RecommendationExplanationDto.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/dto/MatchReasonRequest.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/dto/MatchReasonDetailDto.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/service/RecommendationExplainabilityService.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/service/impl/RecommendationExplainabilityServiceImpl.java` (New)
- `src/main/java/com/hyrrapp/modules/recommendation/explainability/controller/RecommendationExplainabilityController.java` (New)
- `src/main/java/com/hyrrapp/config/redis/RedisKeyService.java` (Updated: added `getExplanationKey`)
- `src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java` (Updated: added `invalidateExplanationCache`)

### Frontend (JS & CSS):
- `src/main/resources/static/js/components/recommendations/recommendation-explain.js` (New)
- `src/main/resources/static/css/recommendations.css` (New)

### Tests:
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/service/RecommendationExplainabilityServiceTest.java` (New)
- `src/test/java/com/hyrrapp/modules/recommendation/explainability/controller/RecommendationExplainabilityControllerTest.java` (New)
- `src/test/javascript/recommendation-explainability.test.mjs` (New)

### Documentation:
- `docs/recommendation-engine/module-23/MODULE_23_EXECUTION_STATUS.md` (New)
- `docs/recommendation-engine/module-23/MODULE_23_COMPLETION_REPORT.md` (New)

---

## 12. Verified Test Results

### A. Java Tests (Maven)
- `RecommendationExplainabilityServiceTest`: **8 passed, 0 failed**
  1. `testExplainJobRecommendation` (PASSED)
  2. `testCandidateJobMatchExplanation` (PASSED)
  3. `testUnverifiedVersusUnmatchedCandidateJobMatching` (PASSED)
  4. `testExplainCompanyRecommendation` (PASSED)
  5. `testExplainPeopleRecommendation` (PASSED)
  6. `testExplainRecruiterAction` (PASSED)
  7. `testExplainInterviewPrep` (PASSED)
  8. `testCandidateProfilePrivacyEnforcement` (PASSED)
- `RecommendationExplainabilityControllerTest`: **5 passed, 0 failed**
  1. `testExplainRecommendationEndpoint` (PASSED)
  2. `testEvaluateBatchExplanations` (PASSED)
  3. `testCandidateMatchExplanationEndpoint` (PASSED)
  4. `testGetFactorCategoriesEndpoint` (PASSED)
  5. `testClearExplanationCache` (PASSED)
- Combined Recommendation Suite (Modules 21, 22, 23): **34 passed, 0 failed**.

### B. JavaScript / Node.js Contract Tests
- `recommendation-explainability.test.mjs`: **5 passed, 0 failed**
  1. `ExplanationFactorCategory enum taxonomy and contract integrity` (PASSED)
  2. `FactorStatus classification rules and unverified safety invariant` (PASSED)
  3. `Protected characteristics strictly excluded from explanations` (PASSED)
  4. `Recommendation explanation DTO validation and score consistency` (PASSED)
  5. `Recruiter action explanation grounds urgency in SLA and workflow bottlenecks` (PASSED)
- Platform JavaScript Suite: **203 passed, 0 failed**.

---

## 13. Known Limitations

1. **Natural Language Polishing**: Explanations currently use deterministic templates grounded in structured evidence. If an LLM-based narrative explainer is added in future iterations, it must operate strictly as a formatter for these validated structured factors.
2. **Fine-Grained SLA Hours**: Recruiter action explanations currently display whole days or hours overdue based on workflow timestamps. Finer millisecond intervals are rounded to the nearest hour.

---

## 14. Next Module Recommendation

- **Next Module**: **Module 24 — Recommendation Controls & Personalization Settings**
- **Objective**: Implement user-facing tuning controls, strictness sliders (skills vs location vs company size), industry whitelists/blacklists, and privacy preferences that interact directly with Modules 21, 22, and 23.
