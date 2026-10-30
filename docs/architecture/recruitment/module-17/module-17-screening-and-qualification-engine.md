# Module 17 — Candidate Screening, Qualification & Assessment Rules Engine

## Executive Summary

Module 17 establishes an enterprise-grade, deterministic, and explainable Candidate Screening, Qualification & Assessment Rules Engine for the HirrApp recruitment platform.

Prior to Module 17, application evaluation was performed either through manual recruiter inspection or fragmented questionnaires. Module 17 introduces:
1. **`CandidateScreeningRulesEngine`**: A centralized, deterministic qualification engine evaluating candidate profile data (skills, experience, education, certifications, work authorization, location) and application dynamic form responses against canonical job criteria without AI or black-box heuristics.
2. **Deterministic Evaluation Outcomes**: Clear differentiation among `PASS`, `FAIL`, `NEEDS_REVIEW`, and `INCOMPLETE` (with explicit `missingData` flags).
3. **Module 14 Lifecycle Integration**: Status progressions resulting from screening assessments (such as `SHORTLISTED` and `REJECTED`) strictly route through `ApplicationLifecycleEngine.executeTransition(...)`, preventing unauthorized state manipulation or bypassing transition invariants.
4. **Module 15 ATS Integration**: Exposes screening assessment status, scores, recommendations, and qualification flags directly in candidate application responses and recruiter pipelines.
5. **Human Review & Oversight**: Full support for reviewer evaluations, draft saves, second review requests, and auditable manual overrides.

---

## Architectural Objectives & Non-Negotiables

| Objective | Architectural Mandate |
|:---|:---|
| **Zero AI Functionality** | Strictly no machine learning ranking, automated personality scoring, or opaque NLP evaluation. All outcomes derive from explicit, configured rubric rules. |
| **Deterministic Results** | Given identical candidate data and job criteria, evaluations produce identical scores, reason codes, and outcomes every time. |
| **Explainable Evidence** | Every evaluated item provides stable reason codes, candidate values vs expected thresholds, and explicit missing-data attribution. |
| **No Duplicate Lifecycle Engine** | Module 14 remains the sole authority for state transitions. Module 17 never mutates application lifecycle states directly. |
| **Strict Multi-Tenancy** | Screening criteria and assessments are strictly isolated to the owning company (`companyId`). Cross-company access throws HTTP 403. |
| **PostgreSQL Port 5432 Safety** | No destructive DDL, no table drops or resets. Zero changes to live database infrastructure. |

---

## Component Architecture

```
                               ┌─────────────────────────────────┐
                               │   JobScreeningCriteria & Items  │
                               │  (Rubric, Weights, Thresholds)  │
                               └────────────────┬────────────────┘
                                                │
                                                ▼
┌─────────────────────────┐       ┌─────────────────────────────┐       ┌─────────────────────────┐
│  CandidateProfileDto    │ ----> │ CandidateScreeningRules     │ <---- │    JobApplication       │
│  (Skills, Exp, Edu)     │       │ EngineImpl                  │       │  (FormAnswersJson)      │
└─────────────────────────┘       └──────────────┬──────────────┘       └─────────────────────────┘
                                                 │
                                                 ▼
                               ┌─────────────────────────────────┐
                               │ CandidateScreeningEvaluation    │
                               │ ResultDto (PASS/FAIL/INCOMPLETE)│
                               └────────────────┬────────────────┘
                                                │
                         Manual Review / Scoring│
                                                ▼
                               ┌─────────────────────────────────┐
                               │ ApplicationScreeningAssessment  │
                               │  (Score, Recommendation, Notes) │
                               └────────────────┬────────────────┘
                                                │
                          Shortlist / Reject    ▼
                               ┌─────────────────────────────────┐
                               │    ApplicationLifecycleEngine   │ (Module 14)
                               │  - executeTransition(command)   │
                               └─────────────────────────────────┘
```

---

## Verified Implementation Artifacts

- **Core Engine Interface**: `com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine`
- **Core Engine Implementation**: `com.hyrrapp.modules.recruitment.service.impl.CandidateScreeningRulesEngineImpl`
- **Workflow & Assessment Service**: `com.hyrrapp.modules.recruitment.service.impl.ScreeningWorkflowServiceImpl`
- **REST Controller**: `com.hyrrapp.modules.recruitment.controller.ScreeningWorkflowController`
- **DTOs**: `CandidateScreeningEvaluationResultDto`, `ScreeningItemEvaluationOutcomeDto`, `ScreeningCriteriaDto`, `ScreeningAssessmentDto`
- **Automated Test Suite**: `com.hyrrapp.modules.recruitment.CandidateScreeningAndQualificationEngineTest`

