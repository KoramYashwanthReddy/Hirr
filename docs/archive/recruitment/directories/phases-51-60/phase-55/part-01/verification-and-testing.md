# Module 55 — Verification and Testing Suite

## 1. Testing Strategy

The test harness for Module 55 comprises three distinct layers:
1. **Frontend / JavaScript Unit Tests (`src/test/javascript/module55-calibration.test.mjs`):**
   - Validates mathematical variance algorithms and deterministic verdict logic.
   - Tests decision blocker calculation and readiness states.
   - Verifies HTML sanitization preventing XSS attacks in discussion threads.
2. **Backend Unit & Integration Tests (`src/test/java/com/hyrrapp/modules/recruitment/calibration/HiringCalibrationTest.java`):**
   - Workspace auto-creation and retrieval.
   - Blind screening data masking with Fair Hiring mode (Module 49).
   - Multi-tenant boundary isolation.
   - Reviewer progress state transitions.
   - Scorecard comparison matrix generation and material disparity detection (Zero-AI).
   - Discussion topics, threaded comments with agreement stances, and topic resolution.
   - Action item lifecycle (create, assign, resolve).
   - Consensus recording with immutable history revisions.
   - Decision readiness validation (missing evaluations, open action items, open topics, unrecorded consensus).
   - Official hiring decision delegation to Module 24 (`HiringDecisionEngine`).
3. **Cross-Module Regression Tests:**
   - Multi-module regression verifying that Module 55 causes zero regressions across Modules 50-54 (`RecruiterTalentPoolsTest`, `CandidateCareerAnalyticsTest`, `CandidateInterviewPrepTest`, `CandidateApplicationPlannerTest`, `CandidateCareerPassportTest`).

---

## 2. Test Execution Commands

```powershell
# Run JavaScript verification suite
node --test src\test\javascript\module55-calibration.test.mjs

# Run Module 55 Backend Test Suite
.\mvnw.cmd test '-Dtest=HiringCalibrationTest'

# Run Full Recruiter & Candidate Cross-Module Regression
.\mvnw.cmd test '-Dtest=HiringCalibrationTest,RecruiterTalentPoolsTest,CandidateCareerAnalyticsTest,CandidateInterviewPrepTest,CandidateApplicationPlannerTest,CandidateCareerPassportTest'
```

---

## 3. Test Coverage Matrix

| Test Case | Scope | Expected Outcome | Status |
|---|---|---|---|
| `testZeroAiDisparityRules` | JS Unit | Exact: Agreement (0 variance); Minor: 1.0; Material: $\ge 2.0$; Opposing: Split $\ge 1.5$ | PASS |
| `testDecisionReadinessChecks` | JS Unit | Blocks on missing reviews, open actions, or missing consensus | PASS |
| `testDiscussionXssSanitization` | JS Unit | Escapes script and onerror tags cleanly | PASS |
| `testGetOrCreateWorkspace_AutoCreation` | Backend | Auto-provisions workspace for active requisition | PASS |
| `testGetOrCreateWorkspace_BlindScreeningActive` | Backend | Masks candidate name when Module 49 is active | PASS |
| `testWorkspaceAccess_Unauthorized` | Backend | Blocks cross-tenant access with 401 Unauthorized | PASS |
| `testGetReviewerProgress` | Backend | Correctly flags `COMPLETED` vs `NOT_STARTED` reviewers | PASS |
| `testGetEvaluationComparisonMatrix_WithDisparity` | Backend | Identifies $\Delta \ge 2.0$ as `MATERIAL_DISAGREEMENT` | PASS |
| `testDiscussionTopicsAndComments` | Backend | Creates topic and appends comment with `DISAGREE` stance | PASS |
| `testActionItemLifecycle` | Backend | Assigns action item and marks resolved with audit notes | PASS |
| `testRecordConsensus` | Backend | Commits consensus and persists immutable history record | PASS |
| `testDecisionReadiness_BlockedByUnresolvedItems` | Backend | Evaluates all blockers and blocks decision advancement | PASS |
| `testSubmitOfficialDecision_Success` | Backend | Invokes `hiringDecisionEngine.submitDecision` upon clearance | PASS |
