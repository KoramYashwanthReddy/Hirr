# HUSP Module 68 — Prerequisite Repository Audit Report

## 1. Audit Execution Overview

* **Module**: HUSP Module 68 — Candidate Match Explanation and Evidence-Based Scoring
* **Auditor**: Principal Java Backend Architect, Enterprise Search Relevance Engineer, Recruitment Intelligence Specialist, Senior Full-Stack Developer
* **Repository**: `careertrack-backend`
* **Audit Date**: November 2, 2026
* **Scope**: Verification of architectural foundations, Modules 1–67 status, data models, integration boundaries, scoring systems, and gap identification prior to code implementation.

---

## 2. Review of Modules 1–67 Foundation

| Module Range | Domain / Responsibility | Verification Status in Repository | Reusability for Module 68 |
| :--- | :--- | :--- | :--- |
| **Modules 18, 23** | Unified Search API, Search Orchestration | Implemented in `GlobalSearchController`, `SearchOrchestrationService` | Orchestrates search and top-K candidate retrieval |
| **Modules 25, 26, 30** | Baseline Relevance Ranking, Scoring Properties | Implemented in `com.hyrrapp.search.ranking` | Handles retrieval BM25 text relevance; distinct from recruitment match scoring |
| **Modules 61–65** | Boolean, NLP, Saved Builder, Context, Dynamic Filters | Implemented in `booleanquery`, `naturallanguage`, `querybuilder`, `dynamicfilter` | Provides search query criteria that retrieve candidate cohorts |
| **Module 66** | Recruitment-Specific Skill Matching Engine | Implemented in `com.hyrrapp.search.skillmatching` | **Directly Reusable**: Authoritative source for required & preferred skill coverage, matching methods, and skill evidence |
| **Module 67** | Candidate Experience, Qualification, and Eligibility Matching | Implemented in `com.hyrrapp.search.eligibility` | **Directly Reusable**: Authoritative source for total & relevant experience deduplication, academic hierarchy, certification expiration, and eligibility status |

---

## 3. Data Model Inspection & Reusable Assets

### 3.1 Module 66 Skill Matching
- **`SkillMatchResponseDto`**: Contains `SkillCoverageMetricsDto` (`requiredSkillCoverage`, `preferredSkillCoverage`, `totalRequiredSkills`, `matchedRequiredSkills`, `missingRequiredSkills`, `totalPreferredSkills`, `matchedPreferredSkills`, `missingPreferredSkills`), list of `SkillMatchItemDto` (with `SkillMatchMethod`, `ProficiencyComparison`, `ExperienceComparison`), and lists of matched/missing required/preferred skills.
- **Service**: `RecruitmentSkillMatchingService` and `DefaultRecruitmentSkillMatchingService`.
- **Engine**: `SkillMatchingEngine` (pure, deterministic).

### 3.2 Module 67 Candidate Eligibility
- **`CandidateEligibilityResponseDto`**: Contains `overallStatus` (`EligibilityStatus`), `experienceEvaluation` (`ExperienceEvaluationResultDto`), `educationEvaluation` (`EducationEvaluationResultDto`), `certificationEvaluation` (`CertificationEvaluationResultDto`), and granular `List<EligibilityEvidenceItemDto>`.
- **Service**: `CandidateEligibilityService` and `DefaultCandidateEligibilityService`.
- **Engine**: `CandidateEligibilityEngine`, `EmploymentIntervalMerger`, `QualificationTaxonomyRegistry`.

### 3.3 Search Projection Repositories
- **`CandidateSearchProjectionRepository`**: Provides PostgreSQL-persisted candidate search metadata with tenant and visibility filtering.
- **`JobSearchProjectionRepository`**: Provides PostgreSQL-persisted job requisition specifications.

---

## 4. Identified Gaps to be Addressed in Module 68

1. **Unified Evidence Representation**:
   - Currently, Module 66 outputs `SkillMatchItemDto` and Module 67 outputs `EligibilityEvidenceItemDto`.
   - Module 68 requires a unified `MatchEvidenceItemDto` containing category (`REQUIRED_SKILL`, `PREFERRED_SKILL`, `TOTAL_EXPERIENCE`, `RELEVANT_EXPERIENCE`, `EDUCATION`, `CERTIFICATION`, `EMPLOYMENT_ELIGIBILITY`), evaluation status (`MATCHED`, `PARTIALLY_MATCHED`, `MISSING`, `NOT_MET`, `UNVERIFIED`, `INSUFFICIENT_INFORMATION`), requirement reference, candidate reference, clear neutral explanation, and evidence source.

2. **Deterministic Explainable Match Scoring Model**:
   - While Module 66 calculates skill composite score and Module 67 evaluates discrete eligibility statuses, there is no unified multi-dimensional scoring engine that evaluates all 5 dimensions (Required Skills, Preferred Skills, Relevant Experience, Education, Certifications) into a calibrated $[0.0, 100.0]$ score with explicit formula transparency.
   - Missing dimensions (e.g., job with no preferred skills or no required certifications) must be safely handled without penalizing the candidate.

3. **Separation of Eligibility and Score**:
   - The system must ensure that an ineligible candidate (e.g., failed mandatory certification or work authorization) is clearly flagged with `isEligible = false` and `eligibilityStatus = INELIGIBLE`, with mandatory failure reasons highlighted, while still reporting the objective dimension match scores.

4. **Requirement-Level Natural Explanations**:
   - Need deterministic template-driven explanation generator producing consistent, neutral, audit-proof explanations for every requirement without any AI/LLM.

5. **Versioned Scoring Configuration**:
   - Configurable dimension weights (`requiredSkills: 0.35`, `relevantExp: 0.25`, `education: 0.15`, `certifications: 0.15`, `preferredSkills: 0.10`) with validation and configuration versioning (`v1.0.0`).

6. **REST API & Frontend Match Explanation Modal**:
   - Need dedicated endpoints (`/api/v1/search/match-explanation/...`) and LinkedIn-style interactive modal UI `#srch-match-modal` with score visualization, dimension progress bars, and categorized evidence lists.

---

## 5. Architectural Invariants & Scope Boundaries

1. **Zero AI / LLM / External APIs**: Strictly deterministic rule-based algorithms.
2. **PostgreSQL Authority**: Read from existing projection repositories; no duplicate data stores.
3. **Tenant Isolation**: Mandatory authorization checks asserting `companyId` boundaries and candidate privacy flags.
4. **Non-Discriminatory Compliance**: Zero use of protected characteristics (race, gender, age, religion, disability). Match scores represent alignment with job requirements, not candidate quality or hiring probability.
5. **Preservation of 85-Module Roadmap**: Module 68 only; no touch of Module 69.

