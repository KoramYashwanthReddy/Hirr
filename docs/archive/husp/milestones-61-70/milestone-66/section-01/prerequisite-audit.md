# HirrApp HUSP — Module 66 Prerequisite Audit Report

## Recruitment-Specific Skill Matching Engine

### 1. Audit Metadata
- **Audit Date**: 2026-11-02
- **Auditor Role**: Principal Java Backend Architect, Enterprise Search Engineer, Recruitment Domain Specialist, Senior Full-Stack Developer
- **Target Module**: HUSP Module 66 — Recruitment-Specific Skill Matching Engine
- **Target Repository**: `careertrack-backend`
- **Primary Service**: `services/hyrrapp-search-service`

---

### 2. Architectural Survey & Reused Assets

| Component / Subsystem | Repository Location | Existing Capability | Integration Strategy for Module 66 |
| :--- | :--- | :--- | :--- |
| **Search Projections** | `com.hyrrapp.search.model.JobSearchProjection` & `CandidateSearchProjection` | Authoritative PostgreSQL projection tables (`search_job_projections`, `search_candidate_projections`) storing skills as text/delimited lists and experience years. | Reused directly as primary candidate and job skill sources in the search service. |
| **Search Repositories** | `JobSearchProjectionRepository` & `CandidateSearchProjectionRepository` | JPA repositories supporting lookup by `id`, `companyId`, `userId`, status, and pagination. | Used for authorized loading of job requirements and candidate profiles without duplicate database schemas. |
| **Candidate Skill Models** | `services/hyrrapp-profile-service`: `ProfileSkill` & `CandidateSkill` | Stores candidate skill records with `skillName`, `proficiencyLevel`, `yearsOfExperience`, `isPrimary`, `verifiedStatus`. | Reused as domain reference for skill attributes, proficiency levels, and experience. |
| **Existing Normalization** | `services/hyrrapp-recommendation-service`: `CandidateSkillNormalizationService` | Contains preliminary static mapping dictionary (`CANONICAL_MAPPINGS`). | Serves as baseline for designing the comprehensive, configurable `SkillTaxonomyRegistry` in `hyrrapp-search-service`. |
| **Search Indices & Mappings** | `opensearch/mappings/candidates-index-v1.json` & `jobs-index-v1.json` | OpenSearch mapping models with `attributes.skills` (keyword) and `attributes.skillsText` (text). | Reused for search-time skill retrieval and candidate filtering. |
| **Search Security & RBAC** | `com.hyrrapp.search.security.SearchPrincipal` & `DefaultSearchAuthorizationService` | Authentication principal, roles (`RECRUITER`, `COMPANY_ADMIN`, `CANDIDATE`), company boundaries, tenant context. | Enforces strict caller validation, cross-tenant isolation, and role authorization. |
| **Modules 61–65 Foundation** | `com.hyrrapp.search.booleanquery`, `naturallanguage`, `querybuilder`, `context`, `dynamicfilter` | Complete Boolean AST parser, natural language interpretation, visual query builder, session context, dynamic filtering. | Module 66 integrates with these query enhancers by supplying deterministic skill matching criteria. |
| **Frontend Framework** | `frontend/app/user/search/search.html`, `search.css`, `search.js`, `search.api.js` | Vanilla HTML5/CSS/ES6 search UI. | Extends search results with visual skill-matching coverage badges and detailed match breakdown cards. |

---

### 3. Identified Gaps (What Must Be Implemented in Module 66)

1. **Dedicated Recruitment Skill Matching Subsystem**:
   - No dedicated, explainable skill matching engine currently exists within `hyrrapp-search-service`. Existing matching logic in `hyrrapp-recommendation-service` was designed for candidate-facing recommendations across 7 broad dimensions (Module 16), rather than search-time recruiter evaluations.
2. **Canonical Skill Taxonomy & Synonym Governance**:
   - `hyrrapp-search-service` lacks a local, deterministic, configurable skill taxonomy registry with canonical identifiers, synonym sets, and strict negative matching rules.
3. **Required vs Preferred Skill Disaggregation**:
   - Job skill requirements must be strictly parsed and categorized into required versus preferred skills, preventing conflation in match evaluation.
4. **Deterministic Coverage & Match Explanation Models**:
   - DTOs for `SkillMatchRequest`, `SkillMatchResponseDto`, `SkillMatchItemDto`, `MatchMethod`, `MatchStatus`, `ProficiencyComparisonResult`, and `CoverageMetrics` are missing in `hyrrapp-search-service`.
5. **REST API Endpoints**:
   - Dedicated REST endpoints under `/api/v1/search/skill-matching` for single-pair evaluation, batch candidate ranking against a job, and taxonomy inspection are missing.
6. **Frontend Skill Match View**:
   - Need UI controls to inspect candidate skill coverage directly from search results.

---

### 4. Technical Constraints & Invariants

- **ZERO AI / LLMs**: Matching must be 100% deterministic, rule-based, and explainable.
- **Strict Distinction**: Java $\ne$ JavaScript; Spring $\ne$ Spring Boot; MySQL $\ne$ PostgreSQL; HTML $\ne$ CSS.
- **Tenant Isolation**: Recruiters cannot evaluate candidate-job matches across unauthorized organizational boundaries.
- **Zero Divide-by-Zero**: Jobs with 0 required or preferred skills must produce safe, well-defined 100.0% coverage defaults.
- **No Duplicate Microservices or Databases**: Reuse existing PostgreSQL search projections and Spring Boot architecture.

---

### 5. Audit Verdict: PASS — Ready for Module 66 Implementation.
All prerequisite foundations from Modules 1–65 are verified and operational.
