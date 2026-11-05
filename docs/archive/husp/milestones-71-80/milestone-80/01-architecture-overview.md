# HUSP Module 80: Search Ranking Explainability and Decision Transparency — Architecture Overview

## 1. Executive Summary

Module 80 of the Hirr Unified Search Platform (HUSP) provides a production-grade, evidence-grounded, deterministic ranking explainability system. In enterprise recruitment and talent search, arbitrary or opaque ranking scores undermine recruiter trust, risk compliance penalties, and obscure crucial hiring decisions.

The HUSP Explainability Engine bridges this trust gap by decomposing every search ranking position into its exact constituent factors:
1. Base retrieval relevance scores from Elasticsearch / OpenSearch and database full-text matching.
2. Canonical criteria matching (required vs. preferred skills, role title alignment, location proximity).
3. Candidate qualification and experience alignment (distinguished clearly from raw search relevance).
4. Configured personalization boosts (from Module 71) with explicit preference provenance.
5. Deterministic tie-breaking execution traces (`score DESC -> retrievalIndex ASC -> entityId ASC`).

Crucially, **no factors, weights, or scoring reasons are fabricated or hallucinated**. Every explanation is an auditable, deterministic calculation grounded in the telemetry of the search execution pipeline.

---

## 2. Architectural Placement in HUSP

Module 80 integrates downstream of the query processing, candidate retrieval, and personalization pipeline, and adjacent to the recruitment match engine:

```mermaid
flowchart TD
    UserQuery["Recruiter Query / Filters (Modules 18, 79)"] --> QueryUnderstanding["Query Understanding & Rewriting (Modules 64, 76)"]
    QueryUnderstanding --> RetrievalEngine["OpenSearch & Database Retrieval (Modules 18, 20)"]
    RetrievalEngine --> CandidateScore["Raw Relevance Calculation (0.85 base + name + title)"]
    CandidateScore --> Personalization["Personalized Relevance Optimizer (Module 71)"]
    Personalization --> FinalRanking["Deterministic Ranking & Sorting (Order Index + EntityId)"]
    FinalRanking --> SearchResults["Unified Search Results Page (search.html)"]

    SearchResults -.->|"Click 'Why this rank?'"| ExplainEngine["Explainability Engine (Module 80)"]
    ExplainEngine --> FactorExtraction["Factor & Evidence Deconstruction"]
    ExplainEngine --> RecruitmentMatchDiff["Distinguish Match Fit vs Search Rank"]
    ExplainEngine --> DecisionTrace["Deterministic Step Trace Construction"]
    DecisionTrace --> RESTApi["REST API /api/v1/search/ranking-explanation"]
    RESTApi --> UIModal["Transparent Explainability Dialog"]
```

---

## 3. Core Architectural Principles

1. **Evidence-Based Non-Fabrication Guarantee**:
   The engine only surfaces factors that actually existed and were calculated during execution. If a score factor cannot be numerically verified, it is presented with qualitative grounding or omitted.

2. **Separation of Search Relevance vs. Recruitment Match**:
   Search relevance measures text alignment with query keywords and filters. Recruitment match measures candidate qualifications against job requirements. The system maintains strict conceptual and visual separation between them.

3. **Personalization Transparency**:
   Recruiters must always know whether their preferences altered the order of search results, by how much (+X.X boost), which specific preferences matched, and that personalization is strictly non-exclusionary.

4. **Auditable Decision Tracing**:
   Each ranking explanation includes an ordered decision trace showing how the result progressed from base retrieval to its final rank position, including tie-breaking criteria.

5. **Tenant Isolation and Security**:
   All explanations respect tenant isolation boundaries, company boundaries, and candidate visibility settings. No private or unpermitted data is leaked in evidence snippets.

