# Module 68: Candidate Match Explanation and Evidence-Based Scoring — Architecture

## 1. Executive Summary & System Design

The **Candidate Match Explanation and Evidence-Based Scoring Engine** (Module 68) is an enterprise-grade, deterministic scoring and transparent evidence-generation subsystem within the HirrApp Unified Search Platform (HUSP). It unifies candidate evaluation by communicating *why* a candidate matches a job requisition, which specific requirements are satisfied, which are partially met or unverified, which are missing, and how each requirement contributes to an overall match score.

### Architectural Principles & Platform Governance
1. **Zero AI / Machine Learning**: Purely deterministic scoring, requirement counting, and natural-language templating without probabilistic models, embeddings, neural networks, or LLM-based hallucination risks.
2. **Explainability & Transparency**: Every score calculation is fully broken down into five distinct dimensional contributions (`REQUIRED_SKILLS`, `PREFERRED_SKILLS`, `RELEVANT_EXPERIENCE`, `EDUCATION`, `CERTIFICATIONS`). Every point awarded is backed by an explicit, auditable evidence item.
3. **Decoupled Eligibility vs. Match Score**: Ineligible candidates (e.g. failing mandatory certifications or required minimum experience) maintain their objective technical score (e.g., 92.5%), but are flagged with `isEligible = false`, `eligibilityStatus = INELIGIBLE`, and explicit `unmetMandatoryReasons`. Scores are never artificially zeroed or blended into ambiguous compound numbers.
4. **Non-Discriminatory & Algorithmic Fairness**: Excludes protected characteristics (race, gender, religion, age, disability, nationality) across all data models and evaluation routines.
5. **Regulatory Compliance & Transparency**: Embeds mandatory legal disclaimers stating that evaluations are purely automated informational assessments against configured requisition requirements and do not constitute automated hiring decisions.

---

## 2. Component Collaboration Architecture

```
+--------------------------------------------------------------------------------------------------+
|                                    HIRRAPP SEARCH SERVICE                                        |
+--------------------------------------------------------------------------------------------------+
|                                                                                                  |
|   +--------------------------+    REST API Requests     +------------------------------------+   |
|   |   Frontend Search UX     | -----------------------> |     MatchExplanationController     |   |
|   |  - 📊 Match Modal        |                          |  - POST /evaluate                  |   |
|   |  - Score Hero & Tier     | <----------------------- |  - POST /batch                     |   |
|   |  - 5 Dimension Bars      |    Match Explanation     |  - POST /compare                   |   |
|   |  - Tabbed Evidence Cards |    Response DTO          |  - GET/PUT /config                 |   |
|   +--------------------------+                          +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         |      MatchExplanationService       |   |
|                                                         |  - Tenant Boundary Verifier        |   |
|                                                         |  - Projection Repository Resolver  |   |
|                                                         |  - Atomic Config Manager           |   |
|                                                         +------------------------------------+   |
|                                                            /        |          \                 |
|                                                           /         |           \                |
|                                                          v          |            v               |
|                      +------------------------------------+         |    +--------------------+  |
|                      |  RecruitmentSkillMatchingService   |         |    |CandidateEligibility|  |
|                      |  - Module 66 Skill Engine          |         |    |     Service        |  |
|                      |  - Canonical & Semantic Synonyms   |         |    |  - Module 67 Engine|  |
|                      +------------------------------------+         |    |  - Interval Merger |  |
|                                                                     v    |  - Degree Hierarchy|  |
|                                                         +------------------------------------+   |
|                                                         |    MatchExplanationScoringEngine   |   |
|                                                         |  - Pure Stateless Scoring Engine   |   |
|                                                         |  - Dynamic Weight Redistribution   |   |
|                                                         |  - Evidence Item Normalizer        |   |
|                                                         |  - Natural Language Templating     |   |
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

## 3. Core Engine Workflow

When an authorized user requests a match explanation for candidate $C$ against job $J$:

1. **Authorization & Tenant Isolation**:
   `MatchExplanationService` validates that the requesting `SearchPrincipal` has access to the tenant (`companyId`) associated with both the candidate projection and the job requisition projection.
2. **Authoritative Subsystem Evaluation**:
   - Executes Module 66 (`RecruitmentSkillMatchingService`) to obtain deterministic skill match scores, canonical name mappings, proficiency comparisons, and missing skills.
   - Executes Module 67 (`CandidateEligibilityService`) to obtain comprehensive experience interval calculations, qualification hierarchy checks, certification verifications, and overall eligibility status.
3. **Evidence Extraction & Harmonization**:
   The `MatchExplanationScoringEngine` maps all outputs into a unified list of `MatchEvidenceItemDto` objects spanning 8 standard categories and 7 discrete statuses.
4. **Dynamic Dimension Weighting & Redistribution**:
   The engine checks which of the 5 scoring dimensions are applicable to the job requisition. If a requisition defines 0 preferred skills or 0 required certifications, those non-applicable dimension weights are redistributed proportionally across the remaining applicable dimensions so the effective weight sum remains exactly $1.00$ ($100\%$).
5. **Weighted Score Calculation**:
   Calculates each dimension's contribution: $\text{Weighted Score} = \sum (\text{Raw Score}_i \times \text{Normalized Weight}_i)$.
6. **Explanation Generation & Tier Assignment**:
   Synthesizes deterministic plain-English summaries, tallies requirement counts (mandatory vs. preferred), assigns a qualitative match tier (`EXCELLENT_MATCH`, `STRONG_MATCH`, `MODERATE_MATCH`, `LIMITED_MATCH`, `POOR_MATCH`), and appends the mandatory algorithmic transparency disclaimer.

