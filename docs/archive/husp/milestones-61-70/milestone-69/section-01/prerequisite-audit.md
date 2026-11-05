# HUSP Module 69 — Mandatory Repository Prerequisite Audit
## Cross-Profile Skill and Competency Matching

### 1. Executive Summary

In strict accordance with Section 3 of the **HUSP Module 69 — Cross-Profile Skill and Competency Matching** specification, this document records the comprehensive architectural audit conducted on the HirrApp repository prior to any file modifications or code additions.

The purpose of this audit is to inspect the current state of backend services, search subsystems, projection repositories, taxonomy registries, security boundaries, and frontend assets, identifying all reusable components, domain boundaries, data models, integration contracts, and architectural dependencies across Modules 1 through 68.

---

### 2. Comprehensive 25-Point Audit Matrix

#### 1. Existing HirrApp Backend Architecture
* **Repository Layout**: Multi-module Maven repository with core Spring Boot services:
  - `services/hyrrapp-search-service`: Central unified search platform hosting Modules 1 through 68.
  - `common/`: Shared kernel, security tokens, audit listeners, and global exceptions.
* **Java & Spring Baseline**: Java 21 LTS with Spring Boot 3.x, Spring Data JPA, Spring Security, Hibernate 6, Lombok, MapStruct, and Resilience4j.
* **Component Design**: Pure, stateless computational engines (`@Component`) decoupled from stateful orchestration services (`@Service`) and HTTP endpoints (`@RestController`).

#### 2. HUSP Modules 1–68 Implementation Reports
* Modules 1–62: Full query lifecycle including deterministic natural-language parsing, Boolean AST transformation, and safe OpenSearch DSL compilation.
* Module 63: Visual Query Builder and Saved Query Expressions (`com.hyrrapp.search.querybuilder`).
* Module 64: Context-Aware Search and Dynamic Refinements (`com.hyrrapp.search.context`).
* Module 65: Dynamic Filter Engine and Multi-Criteria Composition (`com.hyrrapp.search.dynamicfilter`).
* Module 66: Recruitment-Specific Skill Matching Engine (`com.hyrrapp.search.skillmatching`).
* Module 67: Candidate Experience, Qualification, and Eligibility Matching (`com.hyrrapp.search.eligibility`).
* Module 68: Candidate Match Explanation and Evidence-Based Scoring (`com.hyrrapp.search.matchexplanation`).
* **All 68 preceding modules are fully implemented, verified, and operational with 0 regressions.**

#### 3. Module 66 Skill Normalization and Matching
* **Registry**: `SkillTaxonomyRegistry` governs 20+ canonical skills across 8 core categories (`Programming Languages`, `Backend Frameworks`, `Frontend Technologies`, `Databases & Storage`, `Cloud Platforms`, `DevOps & Containers`, `Messaging & Streaming`, `Architecture & Protocols`).
* **Canonical Mapping**: Deterministic case-insensitive normalization with technical symbol preservation (`c++`, `c#`, `.net`, `ci/cd`, `node.js`, `vue.js`).
* **Negative Match Rules**: Strict bidirectional negative matching preventing false positives (e.g. `Java` $\neq$ `JavaScript`, `C++` $\neq$ `C#`).
* **Reusability**: Module 69 will reuse `SkillTaxonomyRegistry` as the single authoritative source of truth for canonical skill resolution and synonym lookup.

#### 4. Module 67 Qualification and Eligibility Evaluation
* **Subsystem**: `CandidateEligibilityService` and `CandidateEligibilityEngine`.
* **Experience Engine**: Chronological monthly deduplication (`EmploymentIntervalMerger`) evaluating total vs. relevant experience.
* **Qualification Registry**: `QualificationTaxonomyRegistry` with 7 hierarchical academic tiers (`DOCTORATE` > `MASTERS` > `BACHELORS` > `ASSOCIATES` > `DIPLOMA` > `HIGH_SCHOOL` > `UNSPECIFIED`).
* **Reusability**: Module 69 will leverage Module 67 data contracts when evaluating multi-candidate profile comparisons against candidate experience and qualifications.

#### 5. Module 68 Evidence and Scoring Architecture
* **Subsystem**: `MatchExplanationService` and pure `MatchExplanationScoringEngine`.
* **Evidence Model**: `MatchEvidenceItemDto` with 8 requirement categories and 7 discrete evidence statuses (`MATCHED`, `PARTIALLY_MATCHED`, `MISSING`, `NOT_MET`, `UNVERIFIED`, `INSUFFICIENT_INFORMATION`, `NOT_EVALUATED`).
* **Scoring Rules**: Disaggregation of Score vs. Eligibility, Non-Compensation Rule, and Dynamic Weight Redistribution.
* **Reusability**: Module 69 adopts the same evidence taxonomy, discrete status definitions, and explainable linear reporting conventions.

#### 6. Candidate Profile Domain Model
* **Authoritative Entity**: `CandidateSearchProjection` in `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/model/CandidateSearchProjection.java`.
* **Fields**: `id`, `userId`, `fullName`, `headline`, `location`, `skills` (TEXT), `experienceYears`, `currentCompany`, `avatarUrl`, `publicProfile`, `searchable`, `updatedAt`.
* **Tenant Isolation**: Associated with tenant organizations via user/company metadata.

#### 7. Candidate Skill Records
* **Data Format**: Delimited string tokens (`Java, Spring Boot, PostgreSQL, Docker, AWS`) in `skills` field.
* **Parsing Conventions**: `DefaultRecruitmentSkillMatchingService.parseCandidateSkillsFromProjection` normalizes and extracts `CandidateSkillInputDto` objects.
* **Proficiency & Verification**: Supports explicit proficiency levels (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT`) and `verified` flags.

#### 8. Candidate Employment and Experience Records
* **Storage**: In `search_candidate_projections` (`experienceYears`, `currentCompany`, `headline`), enriched via `CandidateEmploymentHistoryDto` and `CandidateEducationInputDto` in Module 67.
* **Interval Handling**: Handled via `EmploymentIntervalMerger` for gap analysis and overlap elimination.

#### 9. Existing Competency-Related Models
* **Current State**: Module 66 and Module 68 classify skills into functional categories (`Programming Languages`, `Backend Frameworks`, `Databases & Storage`, `Cloud Platforms`, etc.), but currently lack a dedicated cross-profile competency mapping engine that groups multi-domain skills into structured competencies (e.g. `Full-Stack Development`, `Data Architecture`, `DevOps & Cloud Engineering`).
* **Module 69 Role**: Implement a dedicated `CompetencyTaxonomyRegistry` and `CrossProfileMatchingEngine` that provides explicit, evidence-based mappings between canonical skills and structured recruitment competencies.

#### 10. Job Skill and Competency Requirements
* **Authoritative Entity**: `JobSearchProjection` in `search_job_projections`.
* **Fields**: `id`, `title`, `companyName`, `companyId`, `location`, `workMode`, `employmentType`, `experienceLevel`, `department`, `skills` (TEXT), `salaryMin`, `salaryMax`, `currency`, `description`, `status`.
* **Parsing**: Structured into mandatory (`REQUIRED`) vs. soft (`PREFERRED`) requirements.

#### 11. Existing Skill Taxonomy and Canonical Identifiers
* Provided by `SkillTaxonomyRegistry` (Module 66).
* Canonical identifiers are standardized display strings (e.g., `Java`, `Spring Boot`, `PostgreSQL`, `Kubernetes`, `Docker`, `Apache Kafka`, `TypeScript`, `React`).

#### 12. Existing Synonym Mappings
* Stored in `SkillTaxonomyRegistry.lookupIndex`.
* Bidirectional synonyms (e.g. `k8s` $\to$ `Kubernetes`, `postgres` $\to$ `PostgreSQL`, `py` $\to$ `Python`, `drf` $\to$ `Django`).

#### 13. Existing Search Document Models
* `SearchCandidateDocument`: OpenSearch document model for candidate discovery (`index = "hyrrapp_candidates"`).
* Synchronized from PostgreSQL projections via change-data capture / transactional outbox.

#### 14. OpenSearch Mappings and Query Integration
* OpenSearch indexes maintain structured keyword and text fields for candidate skills, title, location, and experience.
* Read models are derived; PostgreSQL remains the authoritative transactional source of truth for recruitment evaluations.

#### 15. PostgreSQL Persistence Conventions
* Hibernate 6 / Spring Data JPA with `search_candidate_projections` and `search_job_projections`.
* All queries filter by primary keys or indexed foreign keys; no raw SQL execution.

#### 16. Redis Caching Conventions
* `DualTierSearchCacheManager`: L1 Caffeine cache (in-memory JVM) + L2 Redis cache.
* Cache keys parameterized with tenant ID, candidate versions, and query hashes.

#### 17. Kafka Event Integration
* Event streams configured for projection updates (`candidate-events`, `job-events`).
* Match evaluation is on-demand and read-only, emitting audit logs without publishing blocking Kafka commands.

#### 18. Spring Security and JWT Authorization
* Authentication via JWT bearer tokens parsed into `SearchPrincipal`.
* Context contains `userId`, `email`, `companyId`, and granted authorities (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN`, `ROLE_USER`).

#### 19. Tenant and Organization Isolation
* Every request asserts `principal.getCompanyId()`.
* Cross-tenant evaluations are strictly prohibited: if any candidate or job in a comparison cohort has a non-matching `companyId`, the request is rejected with `SecurityException` (`403 Forbidden`).

#### 20. Existing Search Ranking and Filtering
* Modules 25, 26, 30: Multi-factor scoring across text relevance, freshness, experience alignment, and geographic proximity.
* Module 69 cross-profile comparison results inform recruiter decision-making without perturbing baseline global text search relevance.

#### 21. Existing Frontend Structure
* Single-page search dashboard in `frontend/app/user/search/`:
  - `search.html`: Semantic HTML structure with accessible WAI-ARIA modals.
  - `search.css`: Unified enterprise styling system.
  - `search.js`: Modular controller orchestrating UI events, API calls, and DOM rendering.
  - `search.api.js`: REST client functions using `apiClient`.

#### 22. Existing API Conventions
* Base URL path: `/api/v1/search/...`.
* Consistent HTTP status codes: `200 OK`, `400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.
* Unified JSON response envelopes and DTO models.

#### 23. Existing Test Infrastructure
* Backend: JUnit 5, Mockito, Spring Boot Test, Maven Surefire (`mvnw.cmd test`).
* Frontend: Node.js native test runner (`node --test`).
* Complete isolation with zero flaky tests or external network requirements.

#### 24. Existing Audit and Logging Conventions
* SLF4J with Logback.
* Structured logging recording principal email, tenant ID, execution latency, and candidate counts without logging PII (Personally Identifiable Information).

#### 25. Previous Module Reports and Known Limitations
* Modules 66, 67, and 68 operate strictly deterministically without AI, LLMs, or heuristic scoring.
* Profile comparisons must be bounded: maximum 10 candidates per comparison request to preserve strict sub-second performance SLAs.
* Incomplete or missing profile records must be surfaced as `NOT_RECORDED` or `INSUFFICIENT_INFORMATION` rather than false negative matches.

---

### 3. Conclusion & Implementation Plan

The audit confirms that all foundational prerequisites are present. Module 69 can be cleanly built by:
1. Creating `com.hyrrapp.search.crossprofile` containing:
   - `CompetencyTaxonomyRegistry`: Server-governed competency framework mapping skills to structured functional competencies.
   - `CrossProfileMatchingEngine`: Pure, stateless, deterministic cross-profile comparison engine computing shared, unique, complementary, and missing skills/competencies.
   - `CrossProfileMatchingService` & `DefaultCrossProfileMatchingService`: Multi-tenant authorization and candidate cohort resolution.
   - DTOs: `CrossProfileComparisonRequest`, `CrossProfileComparisonResponseDto`, `ProfileSkillSummaryDto`, `CompetencyCoverageDto`, `CandidateJobComparisonRequest`, `CandidateJobComparisonResponseDto`.
2. REST Controller: `CrossProfileMatchingController` under `/api/v1/search/cross-profile`.
3. Frontend UI: Adding candidate selection checkboxes, floating comparison bar, and accessible `#srch-cross-profile-modal` in `search.html`, `search.css`, `search.js`, and `search.api.js`.
4. Automated unit, integration, and regression tests verifying 100% green execution across Modules 63–69.

