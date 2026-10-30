# HirrApp Module 49 — Test Results & Verification Evidence

## 1. Test Execution Commands & Environment

* **Execution Command:**
  ```bash
  .\mvnw.cmd test "-Dtest=FairHiringModeAndBlindScreeningTest,ApplicationSubmissionAndDuplicatePolicyTest,ApplicationLifecycleAndStateTransitionTest,AtsAndRecruitmentPipelineManagementTest,ApplicationTransparencyAndResponseCommitmentsTest"
  ```
* **Execution Environment:**
  * OS: Windows 11
  * JDK: Oracle OpenJDK 21.0.3 (64-Bit Server VM)
  * Maven: Apache Maven 3.9.9
  * Test Frameworks: JUnit 5 (Jupiter), AssertJ 3.x, Mockito 5.x (inline-mock-maker)
  * Target PostgreSQL: Host localhost:5432 (strictly preserved and unreset)

---

## 2. Test Execution Summary

| Test Class / Suite | Focus Area | Tests Executed | Failures | Errors | Skipped | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `FairHiringModeAndBlindScreeningTest` | Masking policies, unmasked roles, reveal guardrails, resume blocking, cross-tenant isolation, audit logs | 10 | 0 | 0 | 0 | **PASS** |
| `ApplicationTransparencyAndResponseCommitmentsTest` | Module 48 Candidate Transparency & Response Commitments regression | 8 | 0 | 0 | 0 | **PASS** |
| `ApplicationSubmissionAndDuplicatePolicyTest` | Module 13 Canonical Submission & Duplicate Prevention regression | 14 | 0 | 0 | 0 | **PASS** |
| `ApplicationLifecycleAndStateTransitionTest` | Module 14 Lifecycle Transitions, Concurrency & Invariants regression | 26 | 0 | 0 | 0 | **PASS** |
| `AtsAndRecruitmentPipelineManagementTest` | Module 15 ATS Search, Filtering, Pipeline Metrics regression | 9 | 0 | 0 | 0 | **PASS** |
| **TOTAL** | **Full End-to-End Recruitment Regression Suite** | **67** | **0** | **0** | **0** | **PASS (100%)** |

---

## 3. Detailed Results for `FairHiringModeAndBlindScreeningTest`

1. `testMaskingPolicy_AppliesMaskingDuringScreeningStages`: **PASS** (Candidate identifying name, email, location, avatar, resume URL, and screening answer PII sanitized; original entity unaffected).
2. `testUnmaskedRoles_BypassMasking`: **PASS** (`ROLE_COMPANY_ADMIN` and `ROLE_SUPER_ADMIN` receive unmasked projections).
3. `testControlledReveal_FailsWhenStageNotPermitted`: **PASS** (`SCREENING` stage unmasking attempt rejected with `BadRequestException`).
4. `testControlledReveal_FailsWhenEvaluationRequiredButMissing`: **PASS** (Unmasking rejected when required structured scorecard evaluation is missing).
5. `testControlledReveal_SucceedsWhenPreconditionsMet`: **PASS** (Unmasking succeeds in `INTERVIEW` stage after evaluation; reveal event and audit log recorded).
6. `testControlledReveal_RejectsDuplicateReveal`: **PASS** (Second reveal attempt rejected idempotently).
7. `testResumeDownload_BlockedDuringBlindScreening`: **PASS** (Resume downloads blocked for reviewers during blind screening; unlocked for admins and after reveal).
8. `testCrossTenantIsolation_RejectsUnauthorizedRecruiter`: **PASS** (Recruiter from other company rejected with `AccessDeniedException`).
9. `testConfigurationUpdate_ValidatesStagesAndAudits`: **PASS** (Invalid stage names rejected; valid updates audit-logged).
10. `testFairHiringStatus_AccuratelyReflectsEligibility`: **PASS** (Real-time eligibility flags and restriction reasons verified).
