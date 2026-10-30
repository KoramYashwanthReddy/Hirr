# Module 16 — Test and Verification Report

## 1. Test Suite Summary

The verification strategy for Module 16 encompasses isolated unit testing of the `JobEligibilityEngine`, end-to-end integration with the application submission pipeline, and regression testing across all preceding recruitment modules (Modules 13, 14, 15).

---

## 2. Test Execution Results

| Test Class | Package | Scenarios Tested | Outcome | Duration |
|:---|:---|:---:|:---:|:---:|
| `JobEligibilityAndApplicationIntegrationTest` | `com.hyrrapp.modules.jobs` | 14 | **PASS** | ~0.25 s |
| `AtsAndRecruitmentPipelineManagementTest` | `com.hyrrapp.modules.ats` | 23 | **PASS** | ~0.45 s |
| `ApplicationLifecycleAndStateTransitionTest` | `com.hyrrapp.modules.application.lifecycle` | 17 | **PASS** | ~0.35 s |
| `ApplicationSubmissionAndDuplicatePolicyTest` | `com.hyrrapp.modules.application` | 20 | **PASS** | ~0.40 s |
| `ApplicationPipelineServiceTest` | `com.hyrrapp.modules.application.service` | 7 | **PASS** | ~0.15 s |
| **Total** | | **81** | **ALL PASS (100%)** | **~1.60 s** |

---

## 3. Test Cases in `JobEligibilityAndApplicationIntegrationTest`

### Group 1: Canonical Job Lifecycle & Visibility Decisions
1. `testEligiblePublishedJob`: Verifies that an approved, active, and published job with no restriction flags evaluates to `eligible = true`.
2. `testDraftJobIneligible`: Verifies that `DRAFT` status jobs return `eligible = false`, reason code `JOB_NOT_ACTIVE`.
3. `testClosedJobIneligible`: Verifies that `CLOSED` status jobs return `eligible = false`, reason code `JOB_CLOSED`.
4. `testPausedJobIneligible`: Verifies that `PAUSED` status jobs return `eligible = false`, reason code `JOB_PAUSED`.
5. `testPendingApprovalJobIneligible`: Verifies unapproved jobs return `eligible = false`, reason code `JOB_NOT_APPROVED`.
6. `testNonExistentJobThrowsResourceNotFound`: Evaluates that querying eligibility for non-existent job ID throws HTTP 404 `ResourceNotFoundException`.

### Group 2: Temporal & Publication Window Invariants
7. `testFutureScheduledJobIneligible`: Verifies that jobs with `scheduledPublishAt` in the future return `eligible = false`, reason code `JOB_NOT_YET_PUBLISHED`.
8. `testExpiredJobIneligible`: Verifies that jobs with `expiresAt` in the past return `eligible = false`, reason code `JOB_EXPIRED`.
9. `testApplicationDeadlinePassedIneligible`: Verifies that jobs past `applicationDeadline` return `eligible = false`, reason code `APPLICATION_DEADLINE_PASSED`.
10. `testFutureDeadlineEligible`: Verifies that jobs with a future `applicationDeadline` remain eligible.

### Group 3: Duplicate Prevention & Reapplication Cooldown (REC-001)
11. `testActiveApplicationPreventsReapply`: Verifies that candidates with active non-terminal applications receive `eligible = false`, `hasActiveApplication = true`, reason code `ACTIVE_APPLICATION_EXISTS`.
12. `testHiredCandidateCannotReapply`: Verifies candidates already `HIRED` cannot reapply, reason code `ACTIVE_APPLICATION_EXISTS`.
13. `testRejectedWithin90DaysCooldownBlocked`: Verifies candidates rejected <90 days ago receive `eligible = false`, `cooldownActive = true`, remaining days calculated, reason code `REAPPLICATION_COOLDOWN_ACTIVE`.
14. `testRejectedOver90DaysCanReapply`: Verifies candidates rejected >90 days ago receive `eligible = true`, `canReapply = true`.

### Group 4: Dynamic Form & Document Requirements
15. `testDynamicFormIntegration`: Verifies detection of custom dynamic form schemas, requirement text population, and `formVersionId` reporting.
16. `testMissingResumeRequirementFlagged`: Verifies detection of candidates lacking resumes when job specifies `requireResume = true`.

