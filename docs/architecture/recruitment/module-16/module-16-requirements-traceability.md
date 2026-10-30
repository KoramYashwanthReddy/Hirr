# Module 16 — Requirements Traceability Matrix

## 1. Traceability Overview

This matrix maps each explicit requirement from the Module 16 specification to the corresponding code components, database tables, and automated test scenarios.

---

## 2. Traceability Matrix

| Requirement ID | Requirement Summary | Implementation Artifacts | Verification Test | Status |
|:---|:---|:---|:---|:---:|
| **REQ-16-01** | Single Canonical Job Entity | `com.hyrrapp.modules.superadmin.entity.JobPosting`, `jobs` table | `JobEligibilityAndApplicationIntegrationTest` | **VERIFIED** |
| **REQ-16-02** | Centralized Eligibility Engine | `JobEligibilityEngine`, `JobEligibilityEngineImpl` | `JobEligibilityAndApplicationIntegrationTest` | **VERIFIED** |
| **REQ-16-03** | Job Lifecycle State Enforcement (`ACTIVE`, `PUBLISHED`, `DRAFT`, `CLOSED`, `PAUSED`) | `JobEligibilityEngineImpl.evaluateEligibility` | `testEligiblePublishedJob`, `testDraftJobIneligible`, `testClosedJobIneligible`, `testPausedJobIneligible` | **VERIFIED** |
| **REQ-16-04** | Approval Status Enforcement | `JobEligibilityEngineImpl.evaluateEligibility` | `testPendingApprovalJobIneligible` | **VERIFIED** |
| **REQ-16-05** | Publication Windows & Scheduling (`scheduledPublishAt`, `expiresAt`) | `JobEligibilityEngineImpl.evaluateEligibility` | `testFutureScheduledJobIneligible`, `testExpiredJobIneligible` | **VERIFIED** |
| **REQ-16-06** | Application Deadline Enforcement (`applicationDeadline`) | `JobEligibilityEngineImpl.evaluateEligibility` | `testApplicationDeadlinePassedIneligible`, `testFutureDeadlineEligible` | **VERIFIED** |
| **REQ-16-07** | Duplicate Prevention & 90-Day Cooldown (REC-001) | `JobEligibilityEngineImpl.evaluateEligibility`, `JobApplicationServiceImpl.applyForJob` | `testActiveApplicationPreventsReapply`, `testRejectedWithin90DaysCooldownBlocked`, `testRejectedOver90DaysCanReapply` | **VERIFIED** |
| **REQ-16-08** | Dynamic Application Form Integration | `DynamicJobFormService`, `JobEligibilityEngineImpl`, `apply-job-modal.js` | `testDynamicFormIntegration` | **VERIFIED** |
| **REQ-16-09** | Mandatory Resume Enforcement (`requireResume`) | `JobEligibilityEngineImpl`, `UserDocumentRepository` | `testMissingResumeRequirementFlagged` | **VERIFIED** |
| **REQ-16-10** | TOCTOU Attack Mitigation | `JobApplicationServiceImpl.applyForJob` (server revalidation) | `JobEligibilityAndApplicationIntegrationTest` | **VERIFIED** |
| **REQ-16-11** | Public Job Isolation (No Information Leakage) | `JobPostingRepository.findPublicJobById` | `JobEligibilityAndApplicationIntegrationTest` | **VERIFIED** |
| **REQ-16-12** | Database Safety (Port 5432, No Destructive DDL) | `schema.sql`, PostgreSQL configuration | Manual audit, zero DDL execution | **VERIFIED** |

