# HUSP Module 70 — Candidate Comparison & Evaluation Architecture

## 1. Architectural Scope and Context

**HUSP Module 70 — Recruitment Search Result Comparison and Evaluation** provides a unified, deterministic, multi-dimensional evaluation and comparison capability for candidate cohorts retrieved from search.

It integrates directly with the foundation laid in Modules 66 through 69:
- **Module 66**: Recruitment-Specific Skill Matching Engine (Required vs Preferred skills, synonyms, canonical representations).
- **Module 67**: Candidate Experience, Qualification, and Eligibility Matching (Professional tenure, intervals, degree levels, certifications).
- **Module 68**: Candidate Match Explanation and Evidence-Based Scoring (Multi-dimensional scoring, quality tiers, audit evidence).
- **Module 69**: Cross-Profile Skill and Competency Matching (7 functional competencies, shared and unique skills).

```text
┌─────────────────────────────────────────────────────────────────────────────┐
│                          HUSP Search Workflow                               │
│            (Boolean, Natural Language, Dynamic Filters, Modules 61-65)      │
└──────────────────────────────────────┬──────────────────────────────────────┘
                                       │ Candidate Result Cohort (2-10 Profiles)
                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                   Module 70 Comparison & Evaluation Engine                 │
│              (CandidateComparisonEvaluationEngine, Pure & Stateless)        │
├───────────────────┬───────────────────┬───────────────────┬─────────────────┤
│ Module 66: Skills │ Module 67: Elig.  │ Module 68: Scores │ Module 69: Comp.│
│ Required/Preferred│ Exp/Edu/Certs/Tier│ Match Explanation │ 7 Competencies  │
└───────────────────┴───────────────────┴───────────────────┴─────────────────┘
                                       │
                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                    Aggregated Comparative Evaluation                         │
│  - Side-by-Side Dimension Matrix (Columns = Candidates, Rows = Criteria)    │
│  - Deterministic Comparative Insights (Shared, Unique, Gaps, Advantages)   │
│  - Candidate Summaries (Score, Tier, Eligibility, Strengths, Gaps)         │
├──────────────────────────────────────┬──────────────────────────────────────┤
│ PostgreSQL Saved Snapshots           │ RFC-4180 CSV Report Export           │
│ (search_saved_candidate_comparisons) │ (Multi-column formatted report)      │
└──────────────────────────────────────┴──────────────────────────────────────┘
```

---

## 2. Core Components and Responsibilities

### 2.1 Pure Calculation Engine (`CandidateComparisonEvaluationEngine.java`)
- **Stateless & Deterministic**: Pure function taking authoritative domain projections (`JobSearchProjection`, `List<CandidateSearchProjection>`) and pre-computed evaluation results from Modules 66, 67, and 68.
- **Zero AI / LLM / Probabilistic Inferences**: Relies strictly on set-theoretic intersections, exact threshold checks, and server-governed taxonomy mappings.
- **Non-Interfering Human Decision Support**: Formats factual evidence for human recruitment review; never automatically selects, ranks, or rejects candidates for employment.

### 2.2 Service Orchestrator (`DefaultCandidateComparisonService.java`)
- **Cohort Bound Enforcement**: Guarantees cohorts are strictly bounded ($2 \le K \le 10$). Rejects single-candidate or oversized requests with `IllegalArgumentException`.
- **Authoritative Data Resolution**: Resolves candidate profiles and job requisitions from PostgreSQL authoritative repositories rather than trusting frontend payload attributes.
- **Strict Tenant Boundary Verification**: Verifies `companyId` across all candidate profiles and the target requisition. If any entity belongs to another tenant, fails fast with `SecurityException` (`403 Forbidden`).
- **Snapshot Persistence**: Saves comparison metadata in `search_saved_candidate_comparisons` and handles tenant-isolated retrieval, reopening, and deletion.
- **RFC-4180 CSV Generation**: Streams a structured side-by-side comparison table including metadata, candidate columns, evaluation dimensions, comparative insights, and legal disclaimers.

### 2.3 REST Controller (`CandidateComparisonController.java`)
- Standardized REST endpoints under `/api/v1/search/comparison`:
  - `POST /evaluate`: Executes live evaluation against target requisition.
  - `POST /save`: Persists a comparison snapshot.
  - `GET /saved`: Lists saved snapshots for the caller's tenant.
  - `GET /saved/{id}`: Reopens a specific saved snapshot.
  - `DELETE /saved/{id}`: Deletes a saved snapshot.
  - `POST /export`: Streams CSV export.

---

## 3. Data Flow Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter / Hiring Team
    participant UI as Search UI (search.html/js)
    participant Ctrl as CandidateComparisonController
    participant Svc as DefaultCandidateComparisonService
    participant Engine as CandidateComparisonEvaluationEngine
    participant Repo as PostgreSQL Repositories

    Recruiter->>UI: Selects 2-10 candidates from search results
    Recruiter->>UI: Clicks "📊 Evaluate Against Job"
    UI->>Ctrl: POST /api/v1/search/comparison/evaluate {jobId, candidateIds}
    Ctrl->>Svc: evaluateComparison(request, principal)
    Svc->>Repo: Validate & load JobSearchProjection (check tenant)
    Svc->>Repo: Validate & load CandidateSearchProjections (check tenant)
    par Delegate to Modules 66, 67, 68
        Svc->>Svc: Module 66 SkillMatchRequest
        Svc->>Svc: Module 67 CandidateEligibilityRequest
        Svc->>Svc: Module 68 CandidateMatchExplanationRequest
    end
    Svc->>Engine: evaluateComparison(job, candidates, skillRes, eligRes, explRes)
    Engine-->>Svc: CandidateComparisonEvaluationResponseDto
    Svc-->>Ctrl: 200 OK + Response DTO
    Ctrl-->>UI: Displays Side-by-Side Modal, Matrix, Insights & Summaries
```

