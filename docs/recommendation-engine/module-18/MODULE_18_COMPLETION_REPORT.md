# MODULE 18: SIMILAR CANDIDATE & TALENT POOL RECOMMENDATION ENGINE
## Architectural Completion & Verification Report

**Module**: Module 18 — Similar Candidate & Talent Pool Recommendation Engine  
**Owning Phase**: Phase 4 — Recruiter Talent Discovery & Requisition Matching  
**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Next Module**: **Module 19 — Hiring Manager Requisition Action Engine**  

---

## 1. Executive Summary

Module 18 introduces an enterprise-grade recruitment intelligence capability directly within HirrApp: **Similar Candidate & Talent Pool Recommendation Engine**. Built with Java 21, Spring Boot 3.5.x, PostgreSQL, Redis, and vanilla JavaScript, it empowers authorized recruiters and hiring managers to discover professionals with demonstrable similarities to reference candidates and explore dynamic cohorts of talent organized by technical archetypes and hiring criteria.

### Core Architectural Principles Adhered To

1. **Separation of Candidate Similarity, Job Compatibility, and Pool Relevance**:
   - **Candidate Similarity (`scoreType = "SIMILARITY"`)**: Measures how closely two professional profiles align across technical skills, specialization, career tenure, seniority tier, industry background, qualifications, and role direction.
   - **Candidate-to-Job Compatibility (`scoreType = "JOB_COMPATIBILITY"`)**: Reused from Module 16 (`CandidateJobMatchingService`) to measure candidate alignment against a specific job posting's explicit requirements.
   - **Talent Pool Relevance (`scoreType = "TALENT_POOL_RELEVANCE"`)**: Evaluates a candidate's fit for dynamic cohort definitions (e.g. Java Backend Architecture, Cloud & DevOps, Full Stack Product).
   - Under no circumstances are these three distinct metrics conflated or treated as generic measures of candidate "quality".

2. **Strict Privacy & Eligibility Governance**:
   - **Reference Candidate Exclusion**: A reference candidate is strictly prevented from appearing in their own similarity feed (`self.candidateId != referenceCandidateId`).
   - **Profile Visibility Enforcement**: Candidates with private profiles (`publicVisibility == false`) are excluded from recruiter talent pools and similarity discovery.
   - **Administrative Account Shielding**: Accounts with `Role.ADMIN` or `Role.SUPER_ADMIN` are barred from candidate recommendation feeds to protect internal security and administrative identities.
   - **Dismissal Suppression**: Recruiter dismissals recorded in `recommendation_feedback` are queried and filtered out in real-time.

3. **Zero N+1 Query Architecture**:
   - Candidates are bounded and batch-loaded across profiles (`userProfileRepository.findByUserIdIn`), skills (`userSkillRepository.findByUserIdInWithSkill`), experiences (`userExperienceRepository.findByUserIdIn`), and job preferences (`jobPreferenceRepository.findByUserIdIn`).

4. **Multi-Tenant Server-Side Authorization**:
   - Recruiter permissions are enforced via `RecommendationSecurityValidator`. Recruiter company memberships are verified against the database; client-supplied company IDs and caller identities are never trusted.

5. **Zero Fake Data Policy**:
   - All candidate recommendations, similarity scores, verified skills, and match explanations are derived strictly from active database records, with zero hardcoded mock feeds or fabricated attributes.

---

## 2. Similarity Scoring Architecture (7 Normalized Dimensions)

Candidate similarity is calculated deterministically across 7 normalized dimensions:

| Dimension | Weight | Mathematical Formulation & Evidence Basis |
| :--- | :---: | :--- |
| **Shared Canonical Skills** | **30%** | Jaccard-overlap on canonical skill names with defensible adjacent toolchain mappings (`COMPLEMENTARY_SKILLS`). Verified skills carry primary authority. |
| **Professional Specialization**| **20%** | Semantic alignment of professional headlines, primary engineering tracks (Backend, Frontend, Full Stack, DevOps, Data), and current job position. |
| **Experience Tenure Similarity**| **15%** | Absolute tenure difference normalized against career stage: `1.0 - (abs(diff) / max(tenureA, tenureB, 3.0))`. Prevents penalizing lateral moves. |
| **Seniority Level Alignment** | **10%** | Tiered bracket evaluation (`ENTRY`, `MID`, `SENIOR`, `LEAD`). Exact match awards 10.0 pts; adjacent tier awards 5.0 pts. |
| **Industry & Department** | **10%** | Alignment between past commercial companies, sectors, and preferred job categories. |
| **Structured Qualifications** | **5%** | Academic degrees, disciplines, and engineering qualifications parity. |
| **Role & Career Alignment** | **10%** | Overlap in target career goals and desired job titles from user career preferences. |

Scores are normalized between 0.0% and 100.0% and categorized into deterministic tiers:
- `HIGH_SIMILARITY`: 80.0% – 100.0%
- `MODERATE_SIMILARITY`: 65.0% – 79.9%
- `EMERGING_SIMILARITY`: 50.0% – 64.9%
- `LOW_SIMILARITY`: < 50.0%

---

## 3. Dynamic Talent Pool Discovery Architecture

Recruiters can explore dynamic talent cohorts through multiple contextual modes:

1. **Technical Archetype Pools**:
   - `java-backend`: Java & Spring Enterprise Engineers (Primary skills: Java, Spring Boot, Microservices, PostgreSQL, Docker)
   - `frontend-modern`: Modern Web & UI Engineers (Primary skills: React, TypeScript, JavaScript, Next.js, CSS3)
   - `cloud-devops`: Cloud Infrastructure & DevOps (Primary skills: AWS, Docker, Kubernetes, CI/CD, Terraform)
   - `fullstack`: Full Stack Product Engineers (Primary skills: Java, React, TypeScript, Spring Boot, SQL)
   - `data-engineering`: Data Platforms & Analytics (Primary skills: Python, SQL, Kafka, PostgreSQL, AWS)
   - `recent-applicants`: Active Company In-Pipeline Talent (Candidates who have applied to company requisitions)
2. **Job Requisition Talent Pools**:
   - Anchored on an active job posting (`jobId`).
   - Delegates directly to Module 16 matching engine (`CandidateJobMatchingService.evaluateCandidateForJob`).
   - Labels score strictly as `TALENT_POOL_RELEVANCE`.
3. **Reference Candidate Talent Pools**:
   - Anchored on a peer professional (`referenceCandidateId`).
   - Delegates to Module 18 candidate similarity engine (`SimilarCandidateService.getSimilarCandidates`).
4. **Custom Recruiter-Filtered Pools**:
   - Custom skill, location, seniority, and work arrangement filtering with deterministic tie-breaking on candidate ID.

---

## 4. Redis Caching & Invalidation Integration

- **Similar Candidates Cache Key**:
  `hirr:rec:cand:sim:r:{recruiterId}:ref:{refId}:p{page}:s{size}:{filterHash}`
- **Talent Pool Candidates Cache Key**:
  `hirr:rec:pool:c:{companyId}:r:{recruiterId}:p:{poolId}:p{page}:s{size}:{filterHash}`
- **Talent Pool Archetypes Cache Key**:
  `hirr:rec:tp:archetypes:c:{companyId}`
- **TTL**: 3600 seconds (60 minutes).
- **Invalidation**:
  - `CacheInvalidationService.invalidateSimilarCandidates(candidateId)`: evicts similar candidate caches upon candidate profile/skill changes.
  - `CacheInvalidationService.invalidateTalentPools(companyId)`: evicts archetype and pool caches upon application/requisition updates.

---

## 5. REST API Specifications

### Candidate Similarity APIs (`/api/v1/recommendations/candidates`)

1. **`GET /api/v1/recommendations/candidates/{candidateId}/similar`**:
   - Returns paginated professionals similar to a reference candidate.
   - Response: `ApiResponse<PageResponse<SimilarCandidateDto>>`
2. **`GET /api/v1/recommendations/candidates/compare`**:
   - Compares two candidates side-by-side (`referenceCandidateId`, `targetCandidateId`).
   - Returns detailed 7-dimension score breakdown: `ApiResponse<SimilarCandidateDto>`

### Talent Pool APIs (`/api/v1/recommendations/talent-pools`)

3. **`GET /api/v1/recommendations/talent-pools`**:
   - Returns available talent pool archetypes with live candidate count, average tenure, and applicant metrics.
   - Response: `ApiResponse<List<TalentPoolSummaryDto>>`
4. **`GET /api/v1/recommendations/talent-pools/{poolId}`**:
   - Returns detailed metadata and criteria for a specific talent pool.
   - Response: `ApiResponse<TalentPoolSummaryDto>`
5. **`GET /api/v1/recommendations/talent-pools/candidates`**:
   - Discovers and ranks candidates within a talent pool archetype or custom criteria.
   - Supports filters: `poolId`, `jobId`, `referenceCandidateId`, `skills`, `seniority`, `minExperience`, `maxExperience`, `location`, `workMode`, `minScore`, `hasApplied`, `query`, `sortBy`, `sortDirection`.
   - Response: `ApiResponse<PageResponse<TalentPoolCandidateDto>>`

---

## 6. Recruiter Frontend UI Integration

1. **Candidate Profile (`/app/recruiter/candidate-profile/`)**:
   - Added **Similar Professionals** section card to `candidate-profile.html`.
   - Displays avatar, name, headline, tenure, similarity score badge (`XX% Similarity`), shared skill chips, and authorized "View Profile" button.
   - Integrated `getSimilarCandidates` in `candidate-profile.api.js` and rendered via `candidate-profile.js`.
2. **Candidates Workspace (`/app/recruiter/candidates/`)**:
   - Added Discovery Mode Switcher (`Job Requisitions` vs `Talent Pools`).
   - Dynamic archetype selector chips with live candidate counts.
   - Score badges that strictly distinguish `Similarity`, `Pool Relevance`, and `Compatibility`.

---

## 7. Automated Testing & Verification Results

### Java Test Suite
- Total recommendation engine tests executed: **289**
- Test Failures: **0**
- Test Errors: **0**
- Test Skipped: **0**
- Execution Time: **30.171 s**
- Build Result: **BUILD SUCCESS**

### JavaScript Test Suite (Node.js Test Runner)
- Total tests executed across entire repository: **177**
- Test Pass: **177**
- Test Fail: **0**
- Execution Time: **4.13 s**

---

## 8. Authoritative Roadmap Alignment & Next Module

- **Current Module Verified**: Module 18 — Similar Candidate & Talent Pool Recommendation Engine (**COMPLETE & VERIFIED**)
- **Next Module Verified**: **Module 19 — Hiring Manager Requisition Action Engine**
