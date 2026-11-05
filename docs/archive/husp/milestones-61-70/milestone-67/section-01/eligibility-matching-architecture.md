# Module 67: Candidate Experience, Qualification, and Eligibility Matching — Architecture

## 1. Executive Summary & System Design

The **Candidate Experience, Qualification, and Eligibility Matching Engine** (Module 67) is an enterprise-grade, deterministic evaluation subsystem within the HirrApp Unified Search Platform (HUSP). It evaluates whether a candidate's recorded employment history, academic qualifications, and professional certifications satisfy the mandatory and preferred criteria defined in a job requisition.

In strict adherence to platform governance:
- **Zero AI / Machine Learning**: No probabilistic language models, fuzzy heuristics, or LLM-based guesses.
- **Explainability**: Every determination generates a structured evidence record with plain-English rationales.
- **Fairness & Privacy**: Protected personal characteristics (race, religion, caste, gender, sexual orientation, disability) are strictly excluded from all data models and evaluation logic.
- **Compliance Disclaimer**: An eligibility outcome is an assessment against configured job criteria and must **not** be presented as an automated hiring decision.

---

## 2. Component Collaboration Architecture

```
+--------------------------------------------------------------------------------------------------+
|                                    HIRRAPP SEARCH SERVICE                                        |
+--------------------------------------------------------------------------------------------------+
|                                                                                                  |
|   +--------------------------+    REST API Requests     +------------------------------------+   |
|   |   Frontend Search UX     | -----------------------> |   EligibilityMatchingController    |   |
|   |  - Eligibility Modal     |                          |  - /evaluate                       |   |
|   |  - Status Verdict Badge  | <----------------------- |  - /batch                          |   |
|   |  - Evidence List & Gaps  |    Eligibility Response  |  - /combined                       |   |
|   +--------------------------+                          |  - /levels                         |   |
|                                                         +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         |    CandidateEligibilityService     |   |
|                                                         |  - Tenant Boundary Verifier        |   |
|                                                         |  - Projection Repository Resolver  |   |
|                                                         +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|   +------------------------------------+                |     CandidateEligibilityEngine     |   |
|   |   QualificationTaxonomyRegistry    | <------------- |  - Interval Deduplication Merger   |   |
|   |  - Academic Tiers (Rank 0-6)       |                |  - Qualification Level Hierarchy   |   |
|   |  - Field-of-Study Equivalencies    |                |  - Certification Expiry Verifier   |   |
|   +------------------------------------+                |  - Traceable Evidence Generator    |   |
|                                                         +------------------------------------+   |
|                                                                     |                            |
|                                                                     v                            |
|                                                         +------------------------------------+   |
|                                                         |   RecruitmentSkillMatchingService  |   |
|                                                         |  - Module 66 Skill Integration     |   |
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

## 3. Core Subsystems

### 3.1. `EmploymentIntervalMerger`
- Calculates total non-overlapping months of professional experience by sorting and merging concurrent date ranges.
- Evaluates relevant experience against domain keywords across employment title, skills used, and job descriptions.
- Prevents double-counting simultaneous employments.

### 3.2. `QualificationTaxonomyRegistry`
- Maps degree titles into normalized `QualificationLevel` tiers:
  $$\text{DOCTORATE (6)} > \text{MASTERS (5)} > \text{BACHELORS (4)} > \text{ASSOCIATES (3)} > \text{DIPLOMA (2)} > \text{HIGH\_SCHOOL (1)}$$
- Governs approved, documented field-of-study equivalencies (e.g. Computer Science $\approx$ Information Technology / Computer Engineering).

### 3.3. `CandidateEligibilityEngine`
- Pure, stateless evaluation component.
- Assesses experience, qualification, certification expiration, work modes, and employment types.
- Derives the overall `EligibilityStatus` (`ELIGIBLE`, `POTENTIALLY_ELIGIBLE`, `INELIGIBLE`, `INSUFFICIENT_INFORMATION`, `NOT_EVALUATED`).

### 3.4. `DefaultCandidateEligibilityService`
- Orchestrates domain projection retrieval and enforces tenant isolation (`principal.companyId == job.companyId`).
- Integrates with Module 66 to provide combined evaluations without conflating skill coverage scores with eligibility status.

