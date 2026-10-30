# Module 23: Requirements Traceability Matrix

## 1. Overview

This matrix maps every functional and architectural requirement of **Module 23 — Interview Evaluation, Scorecards & Structured Feedback Engine** to its concrete architectural component, implementation file, schema change, and automated test.

---

## 2. Requirements Traceability Matrix

| Requirement ID | Requirement Description | Implementation Component | Source / Schema File | Verification Test |
|:---|:---|:---|:---|:---|
| **REQ-23.1** | Configurable Evaluation Scorecards & Rubrics | `Scorecard`, `ScorecardCriterion`, `ScorecardServiceImpl.createDraftScorecard` | `com.hyrrapp.modules.evaluation.entity.Scorecard`, `ScorecardCriterion` | `createDraftScorecard_Success`, `createDraftScorecard_DuplicateTitle_Throws` |
| **REQ-23.2** | Immutable Scorecard Versioning | `Scorecard.version`, `ScorecardStatus.PUBLISHED`, `ScorecardServiceImpl.publishScorecard` | `ScorecardServiceImpl.java`, `scorecards` table | `updateDraftScorecard_Published_Throws`, `publishScorecard_Success` |
| **REQ-23.3** | Competency-Based Assessment & Bounded Rating Scales | `CompetencyCategory`, `ScorecardCriterion.ratingScaleMin/Max`, `ScorecardServiceImpl.validateCriterion` | `CompetencyCategory.java`, `ScorecardCriterion.java` | `criterionValidation_MinGreaterThanMax_Throws` |
| **REQ-23.4** | Mandatory Written Evidence Constraints | `ScorecardCriterion.requiresWrittenEvidence`, `minEvidenceLength`, `InterviewEvaluationEngineImpl.submitEvaluation` | `InterviewEvaluationEngineImpl.java` | `submitEvaluation_InsufficientEvidence_Throws` |
| **REQ-23.5** | Interviewer-Specific Submissions & Attribution | `InterviewEvaluation.interviewer`, `uk_interview_eval_interview_interviewer` | `InterviewEvaluation.java`, `schema.sql` | `submitEvaluation_Valid_Success`, `submitEvaluation_Duplicate_Throws` |
| **REQ-23.6** | Draft Auto-Save & Resumption | `InterviewEvaluationDraft`, `InterviewEvaluationEngineImpl.saveDraft` | `InterviewEvaluationDraftRepository.java`, `InterviewEvaluationEngineImpl.java` | `saveDraft_Success` |
| **REQ-23.7** | Finite-State Machine & Immutability (`REC-006`) | `EvaluationStatus` (`NOT_STARTED`, `DRAFT`, `SUBMITTED`, `REOPENED`), `InterviewEvaluation.isLocked` | `EvaluationStatus.java`, `InterviewEvaluation.java` | `submitEvaluation_Valid_Success`, `reopenEvaluation_ByRecruiter_Success` |
| **REQ-23.8** | Controlled Reopening & Audited Revision History | `EvaluationRevisionHistory`, `InterviewEvaluationEngineImpl.reopenEvaluation` | `interview_evaluation_history` table, `EvaluationRevisionHistoryRepository.java` | `reopenEvaluation_ByRecruiter_Success`, `reopenEvaluation_ByInterviewer_Denied`, `reopenEvaluation_BlankReason_Throws` |
| **REQ-23.9** | Blind Review Isolation (`REC-006`) | `InterviewEvaluationEngineImpl.getEvaluationsForInterview`, `getEvaluationSummaryForHiringDecision` | `InterviewEvaluationEngineImpl.java` | `blindReview_UnsubmittedInterviewer_CannotSeePeerEvaluations`, `blindReview_SubmittedInterviewer_CanSeePeerEvaluations` |
| **REQ-23.10** | Evaluation Completeness Tracking & Auto-Completion | `EvaluationCompletenessStatus`, `InterviewEvaluationEngineImpl.getEvaluationCompleteness` | `EvaluationCompletenessResponse.java`, `InterviewEvaluationEngineImpl.java` | `evaluationCompleteness_CalculatesAccurately` |
| **REQ-23.11** | Module 24 Hiring Decision Contract | `EvaluationSummaryContract`, consensus algorithm, aggregate score | `EvaluationSummaryContract.java`, `InterviewEvaluationEngineImpl.java` | `module24Summary_CalculatesConsensusAndAggregateScore` |
| **REQ-23.12** | Multi-Tenant Isolation & Candidate Privacy | Controller & Service boundary guards: candidates (`ROLE_USER`) blocked with 403 Forbidden; cross-tenant blocked | `ScorecardController.java`, `InterviewEvaluationController.java`, `InterviewEvaluationEngineImpl.java` | `candidate_ForbiddenFromAccessingEvaluations`, `tenantIsolation_CrossCompanyAccessDenied` |
| **REQ-23.13** | Frontend Client Adapter | `interview-evaluation.api.js` | `src/main/resources/static/app/recruiter/interview-evaluation.api.js` | Full API contract alignment |
| **REQ-23.14** | Database Migrations & Safe Schema | Flyway / Manual DDL Migration | `src/main/resources/db/manual/V97_1__interview_evaluation_scorecards_and_feedback.sql`, `schema.sql` | Migration execution verification |

