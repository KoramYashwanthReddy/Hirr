# Module 69: Cross-Profile Skill and Competency Matching — Architecture

## 1. Executive Summary & System Design

The **Cross-Profile Skill and Competency Matching Engine** (Module 69) is an enterprise-grade, deterministic matching subsystem within the HirrApp Unified Search Platform (HUSP). It identifies shared skills, unique candidate advantages, complementary functional capabilities, and competency coverage across multiple authorized candidate profiles and job requisition requirements.

### Architectural Principles & Platform Governance
1. **Zero AI / Machine Learning**: Purely deterministic matching and taxonomy lookups without probabilistic language models, embeddings, neural networks, or LLM-based hallucination risks.
2. **Canonical Skill Harmonization**: Leverages Module 66's `SkillTaxonomyRegistry` as the single authoritative source of truth for canonical skill resolution, synonym mapping, and negative matching rules (preventing false equivalencies such as `Java` $\ne$ `JavaScript`).
3. **Structured Competency Modeling**: Organizes canonical skills into 7 formal functional competency categories (`Core Software Programming`, `Backend System Engineering`, `Frontend & User Interface Development`, `Database & Data Architecture`, `Cloud Platforms & DevOps`, `Event Streaming & Messaging`, `API & Integration Architecture`) without inventing ungrounded equivalencies.
4. **Decoupled Similarity vs. Candidate Quality**: Cross-profile similarity or complementary overlap metrics represent objective profile alignment and are **never** represented as hiring recommendations, candidate quality scores, or employment probabilities.
5. **Non-Discriminatory & Algorithmic Fairness**: Excludes all protected personal characteristics (race, gender, religion, age, disability, nationality) across all data models and evaluation routines.

---

## 2. Component Collaboration Architecture

```
+--------------------------------------------------------------------------------------------------+
|                                    HIRRAPP SEARCH SERVICE                                        |
+--------------------------------------------------------------------------------------------------+
|                                                                                                  |
|   +--------------------------+    REST API Requests     +------------------------------------+   |
|   |   Frontend Search UX     | -----------------------> |   CrossProfileMatchingController   |   |
|   |  - Floating Compare Bar  |                          |  - POST /compare-profiles          |   |
|   |  - ⚖️ Cross-Profile Modal| <----------------------- |  - POST /compare-against-job       |   |
|   |  - Skill Matrix Table    |    Comparison Response   |  - GET /competency-framework       |   |
|   |  - Competency Tabs       |    DTOs                  +------------------------------------+   |
|   +--------------------------+                                             |                     |
|                                                                            v                     |
|                                                         +------------------------------------+   |
|                                                         |    CrossProfileMatchingService     |   |
|                                                         |  - Tenant Boundary Verifier        |   |
|                                                         |  - Candidate Cohort Resolver       |   |
|                                                         |  - Job Requirement Parser          |   |
|                                                         +------------------------------------+   |
|                                                            /        |          \                 |
|                                                           /         |           \                |
|                                                          v          |            v               |
|                      +------------------------------------+         |    +--------------------+  |
|                      |        SkillTaxonomyRegistry       |         |    | CompetencyTaxonomy |  |
|                      |  - Module 66 Canonical Engine      |         |    |     Registry       |  |
|                      |  - Canonical & Semantic Synonyms   |         |    |  - 7 Competencies  |  |
|                      |  - Negative Match Protection       |         |    |  - Explicit Maps   |  |
|                      +------------------------------------+         |    +--------------------+  |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         |     CrossProfileMatchingEngine     |   |
|                                                         |  - Pure Stateless Comparison       |   |
|                                                         |  - Shared vs Unique Calculation    |   |
|                                                         |  - Complementary Skill Detection   |   |
|                                                         |  - Deterministic Summary Builder   |   |
|                                                         +------------------------------------+   |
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

## 3. End-to-End Execution Flow

When an authorized recruiter or hiring manager selects a cohort of candidates ($2 \le K \le 10$) to compare:

1. **Authorization & Tenant Boundary Check**:
   `DefaultCrossProfileMatchingService` asserts that the authenticated principal possesses recruiter/hiring-manager permissions and that all requested candidates and target job requisitions belong to the caller's tenant (`companyId`).
2. **Canonical Skill Normalization**:
   Raw candidate skill records are split and passed to `SkillTaxonomyRegistry.resolveCanonical(...)`. Case, whitespace, and punctuation variations are resolved to standardized canonical display strings while preserving technical symbols (`c++`, `c#`, `.net`, `ci/cd`, `node.js`, `vue.js`).
3. **Cross-Profile Set Comparison**:
   The `CrossProfileMatchingEngine` calculates the intersection and set differences:
   - Skills present in all $K$ candidates $\implies$ `sharedAllSkills` (`CrossProfileComparisonStatus.SHARED`).
   - Skills present in $\ge 2$ but $< K$ candidates $\implies$ `sharedSubsetSkills` (`CrossProfileComparisonStatus.SHARED`).
   - Skills present in exactly 1 candidate $\implies$ `uniqueSkillsByCandidate` (`CrossProfileComparisonStatus.UNIQUE`).
4. **Complementary Capability Detection**:
   For unique skills, the engine queries `CompetencyTaxonomyRegistry.areSkillsComplementary(...)`. If Candidate A provides Database competencies while Candidate B provides Frontend or DevOps competencies, those capabilities are classified as `COMPLEMENTARY`.
5. **Competency Coverage Analysis**:
   The cohort's aggregated skills are evaluated against the 7 functional competency definitions, calculating contributing skills, missing mapped skills, and overall cohort competency coverage percentage.

