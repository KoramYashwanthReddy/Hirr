# Module 66: Recruitment-Specific Skill Matching Engine — Architecture

## 1. Executive Summary & Architectural Overview

The **Recruitment-Specific Skill Matching Engine** (Module 66) is a deterministic, explainable, and configurable evaluation subsystem integrated directly into the HirrApp Unified Search Platform (HUSP). It provides recruitment teams and hiring managers with mathematically verified matching scores, coverage metrics, and audit-level evidence between candidate skill sets and job requisition requirements.

In strict adherence to enterprise governance, this engine operates **without artificial intelligence, large language models (LLMs), machine learning heuristics, or non-deterministic probabilistic models**. All calculations are reproducible, auditable, and grounded in explicit server-side taxonomy registries and negative-matching guardrails.

```
+--------------------------------------------------------------------------------------------------+
|                                HIRRAPP UNIFIED SEARCH PLATFORM (HUSP)                            |
+--------------------------------------------------------------------------------------------------+
|                                                                                                  |
|   +--------------------------+    REST API Requests     +------------------------------------+   |
|   |   Frontend Search UX     | -----------------------> |    SkillMatchingController         |   |
|   |  - Match Modal Dialog    |                          |  - /evaluate                       |   |
|   |  - Target Banner & Score | <----------------------- |  - /batch                          |   |
|   |  - Audit Evidence List   |    Evaluation Response   |  - /synonyms                       |   |
|   +--------------------------+                          +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         | RecruitmentSkillMatchingService    |   |
|                                                         |  - Tenant Isolation Enforcer       |   |
|                                                         |  - Search Projection Resolver      |   |
|                                                         +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|   +--------------------------+                          |      SkillMatchingEngine           |   |
|   |  SkillTaxonomyRegistry   | <----------------------- |  - 70/30 Composite Weighting       |   |
|   |  - Canonical Mappings    |     Taxonomy & Negative  |  - Req vs Pref Coverage Calculator |   |
|   |  - Synonyms & Normalizer |     Rule Lookups         |  - Proficiency & Exp Comparison    |   |
|   |  - Negative Boundaries   |                          |  - Traceable Evidence Generator    |   |
|   +--------------------------+                          +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         |    PostgreSQL Authoritative DB     |   |
|                                                         |  - search_candidate_projections    |   |
|                                                         |  - search_job_projections          |   |
|                                                         +------------------------------------+   |
+--------------------------------------------------------------------------------------------------+
```

---

## 2. Core Architectural Components

### 2.1. Server-Governed Registry: `SkillTaxonomyRegistry`
- **Location**: `com.hyrrapp.search.skillmatching.SkillTaxonomyRegistry`
- **Responsibility**: Houses canonical skill terms, validated synonym aliases, normalization rules, and hard negative-match constraints.
- **Characteristics**: Singleton Spring component initialized at application bootstrap. Completely immutable at runtime; guarantees consistent categorization across all evaluation sessions.

### 2.2. Pure Evaluation Algorithm: `SkillMatchingEngine`
- **Location**: `com.hyrrapp.search.skillmatching.SkillMatchingEngine`
- **Responsibility**: Pure, stateless mathematical engine.
- **Functions**:
  1. Disaggregates job requirements into `REQUIRED` and `PREFERRED` groups.
  2. Evaluates candidate skills against requirements using tiered matching methods: `EXACT`, `NORMALIZED`, `CANONICAL`, `CONFIGURED_SYNONYM`, `RELATED_SKILL`, and `NONE`.
  3. Enforces negative matching constraints (e.g. `Java` $\ne$ `JavaScript`).
  4. Calculates quantitative coverage:
     $$\text{Required Coverage} = \frac{\text{Matched Required}}{\text{Total Required}} \times 100$$
     $$\text{Preferred Coverage} = \frac{\text{Matched Preferred}}{\text{Total Preferred}} \times 100$$
     $$\text{Composite Score} = (0.70 \times \text{Required Coverage}) + (0.30 \times \text{Preferred Coverage})$$
  5. Compares experience years and proficiency levels.
  6. Generates human-readable, auditable evidence records for each requirement.

### 2.3. Enterprise Orchestrator: `DefaultRecruitmentSkillMatchingService`
- **Location**: `com.hyrrapp.search.skillmatching.DefaultRecruitmentSkillMatchingService`
- **Responsibility**: Coordinates domain entity lookup from `JobSearchProjectionRepository` and `CandidateSearchProjectionRepository`.
- **Isolation**: Strictly enforces tenant boundaries (`tenantId` matching) and verifies user roles (`RECRUITER`, `HIRING_MANAGER`, `ADMIN`, `SUPER_ADMIN`).

### 2.4. REST Presentation Layer: `SkillMatchingController`
- **Location**: `com.hyrrapp.search.controller.SkillMatchingController`
- **Endpoints**:
  - `POST /api/v1/search/skill-matching/evaluate`: Single candidate vs single job requisition.
  - `POST /api/v1/search/skill-matching/batch`: Batch multi-candidate evaluation for a job requisition.
  - `GET /api/v1/search/skill-matching/synonyms`: Public read-only inspection of configured canonical taxonomy entries.

---

## 3. Storage and Authority Guarantees

1. **PostgreSQL as Sole Authority**: Candidate profiles, skills, experience, and job requisitions originate from PostgreSQL relational projection tables (`search_candidate_projections` and `search_job_projections`).
2. **OpenSearch as Derived Index**: Search retrieval uses OpenSearch; skill matching calculations are derived from authoritative projections without mutating search indexes.
3. **Multi-Tenant Partitioning**: All lookups require valid authenticated tenant context. Cross-tenant evaluations are blocked with `SearchSecurityException` (HTTP 403).

---

## 4. Integration with Previous HUSP Modules

- **Module 61 (Boolean Search)**: Skills parsed from Boolean expressions are aligned with canonical taxonomy terms.
- **Module 62 (Natural Language Parsing)**: Extracted skill entities map directly into the canonical registry.
- **Module 63 (Query Builder)**: Field `skills` and `experienceLevel` feed into the matching engine.
- **Module 64 (Context-Aware Search)**: Retains active candidate/job context during refinements.
- **Module 65 (Dynamic Filters)**: Dynamic filter outputs can be piped into batch skill evaluation requests.
