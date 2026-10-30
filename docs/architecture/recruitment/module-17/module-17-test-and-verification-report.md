# Module 17 — Test and Verification Report

## 1. Test Suite Summary

The verification strategy for Module 17 encompasses isolated unit testing of the deterministic `CandidateScreeningRulesEngine`, validation of the `ScreeningWorkflowService` lifecycle and ATS integration, and regression testing across preceding recruitment modules (Modules 13, 14, 15, 16).

---

## 2. Test Execution Outcomes

| Test Suite Class | Focus Area | Scenarios Tested | Outcome | Time |
|:---|:---|:---:|:---:|:---:|
| `CandidateScreeningAndQualificationEngineTest` | Qualification Rules, Criteria Validation, Assessment Workflow, Lifecycle Delegation, Tenant Isolation | 14 | **PASS** | 0.59 s |
| `JobEligibilityAndApplicationIntegrationTest` | Canonical Job Eligibility, Lifecycle Visibility, Cooldown (REC-001) | 16 | **PASS** | 0.14 s |
| `AtsAndRecruitmentPipelineManagementTest` | Recruiter Assignment, Bulk Transitions, Search & Filtering | 9 | **PASS** | 0.24 s |
| `ApplicationLifecycleAndStateTransitionTest` | Invariant State Matrix, Concurrency, Terminal States | 26 | **PASS** | 0.35 s |
| `ApplicationSubmissionAndDuplicatePolicyTest` | Application Ingestion, Duplicate Prevention, Reapplication | 14 | **PASS** | 0.73 s |
| **Total** | | **79** | **ALL PASS (100%)** | **~2.05 s** |

---

## 3. Detailed Scenarios in `CandidateScreeningAndQualificationEngineTest`

### Group 1: Deterministic Qualification Rule Evaluation
1. `testFullyQualifiedCandidatePasses`: Verifies candidate satisfying experience, skills, education, and work authorization receives `PASS` outcome with score >= 70%.
2. `testCandidateWithInsufficientExperienceFails`: Verifies candidate with 2 years experience against 5 years requirement receives `FAIL` outcome with reason code `EXPERIENCE_BELOW_THRESHOLD`.
3. `testMissingCandidateDataResultsInIncomplete`: Verifies empty profile credentials produce `INCOMPLETE` outcome with `missingData = true` and `EXPERIENCE_DATA_MISSING`, avoiding unfair disqualification.
4. `testJobWithNoCriteriaEvaluatesAsPass`: Verifies jobs without custom criteria evaluate automatically to `PASS` (100.00%).
5. `testEvaluationIsDeterministic`: Verifies that successive evaluation runs on identical data produce identical scores, outcomes, and item counts.

### Group 2: Screening Criteria Configuration & Validation
6. `testConfigureScreeningCriteriaSuccess`: Verifies successful configuration of criteria items and setting of `job.hasScreeningQuestions = true`.
7. `testRejectCriteriaWithBlankName`: Verifies rejection with `BadRequestException` if any item name is blank.
8. `testRejectCriteriaWithNegativeWeight`: Verifies rejection if weight is negative.
9. `testRejectCriteriaWithMinGreaterThanMax`: Verifies rejection if `minScore > maxScore`.

### Group 3: Assessment Submission & Module 14 Lifecycle Integration
10. `testShortlistDelegatesToLifecycleEngine`: Verifies that `SHORTLIST` recommendation constructs an `ApplicationTransitionCommand` and delegates to `ApplicationLifecycleEngine.executeTransition(...)` for `SHORTLISTED` state transition.
11. `testRejectDelegatesToLifecycleEngine`: Verifies that `REJECT` recommendation delegates to `ApplicationLifecycleEngine.executeTransition(...)` for `REJECTED` state transition.
12. `testSecondReviewRequest`: Verifies second review requests update status to `NEEDS_REVIEW` and set `secondReviewerId` without premature state transition.

### Group 4: Tenant Isolation & Authorization Guardrails
13. `testCrossCompanyCriteriaConfigurationDenied`: Verifies recruiter cannot configure criteria for jobs owned by a different company (raises `UnauthorizedException`).
14. `testCrossCompanyApplicationEvaluationDenied`: Verifies recruiter cannot evaluate candidate applications belonging to a different company (raises `UnauthorizedException`).

