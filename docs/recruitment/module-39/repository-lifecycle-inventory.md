# Repository Lifecycle Inventory: Entities, State Machines & Transition Managers

## 1. Overview

This document provides a comprehensive inventory of all lifecycle aggregates, domain state machines, entity definitions, enumeration sets, repositories, and orchestration services governing recruitment lifecycles in the HirrApp repository.

---

## 2. Inventory of Recruitment Lifecycle Entities & Enums

### 2.1 Job Posting Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.JobPosting`
* **Status Enum**: `com.hyrrapp.modules.recruitment.domain.JobPostingStatus`
  * Values: `DRAFT`, `PUBLISHED`, `ACTIVE`, `PAUSED`, `CLOSED`, `ARCHIVED`
* **Transition Logic**: Encapsulated within `JobPostingStatus.canTransitionTo(JobPostingStatus target)` and enforced in `JobPostingService` / `JobLifecycleService`.
* **Repository**: `com.hyrrapp.modules.recruitment.repository.JobPostingRepository`
* **Concurrency Protection**: Managed via `@Version private Long version;`

### 2.2 Application Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.Application`
* **Status Enum**: `com.hyrrapp.modules.recruitment.domain.ApplicationStatus`
  * Canonical Stages: `SUBMITTED`, `UNDER_REVIEW`, `SHORTLISTED`, `SCREENING`, `INTERVIEW_SCHEDULED`, `INTERVIEW_COMPLETED`, `OFFER_PENDING`, `OFFER_EXTENDED`, `OFFER_ACCEPTED`, `PRE_HIRE_VERIFICATION`, `HIRED`
  * Terminal Outcome States: `REJECTED`, `WITHDRAWN`
* **State Machine Engine**: `com.hyrrapp.modules.application.service.ApplicationLifecycleEngine` / `ApplicationLifecycleEngineImpl`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.ApplicationRepository`
* **Concurrency Protection**: Managed via `@Version private Long version;`

### 2.3 Interview Scheduling Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.Interview`
* **Status Enum**: `com.hyrrapp.modules.recruitment.domain.InterviewStatus`
  * Values: `SCHEDULED`, `CONFIRMED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`
* **Type & Round Enums**: `InterviewType`, `InterviewRound`
* **Orchestration Service**: `com.hyrrapp.modules.recruitment.service.InterviewSchedulingService` / `InterviewSchedulingServiceImpl`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.InterviewRepository`
* **Concurrency Protection**: Managed via `@Version private Long version;`

### 2.4 Interview Feedback Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.InterviewFeedback`
* **Recommendation Enum**: `com.hyrrapp.modules.recruitment.domain.InterviewRecommendation`
  * Values: `STRONG_HIRE`, `HIRE`, `NEUTRAL`, `DO_NOT_HIRE`, `STRONG_DO_NOT_HIRE`
* **Service**: `com.hyrrapp.modules.recruitment.service.InterviewFeedbackService`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.InterviewFeedbackRepository`

### 2.5 Hiring Decision Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.HiringDecision`
* **Status Enum**: `com.hyrrapp.modules.recruitment.domain.HiringDecisionStatus`
  * Values: `PENDING`, `APPROVED`, `REJECTED`
* **Service**: `com.hyrrapp.modules.recruitment.service.HiringDecisionService`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository`
* **Precondition Hook**: Must reach `APPROVED` status before an Application is eligible for Job Offer creation.

### 2.6 Job Offer Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.JobOffer`
* **Status Enum**: `com.hyrrapp.modules.recruitment.domain.JobOfferStatus`
  * Values: `DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `DELIVERED`, `ACCEPTED`, `REJECTED`, `EXPIRED`, `CANCELLED`
* **Associated Entities**:
  * `com.hyrrapp.modules.recruitment.domain.OfferApprovalRecord` (Tracks multi-level approval history)
  * `com.hyrrapp.modules.recruitment.domain.OfferDeliveryAttempt` (Tracks idempotent delivery audit logs)
* **Orchestration Service**: `com.hyrrapp.modules.recruitment.service.JobOfferLifecycleService` / `JobOfferLifecycleServiceImpl`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.JobOfferRepository`
* **Concurrency Protection**: Managed via `@Version private Long version;`

### 2.7 Pre-Hire Verification Aggregate
* **Entity Class**: `com.hyrrapp.modules.recruitment.domain.PreHireWorkflow`
* **Workflow Status Enum**: `com.hyrrapp.modules.recruitment.domain.PreHireWorkflowStatus`
  * Values: `NOT_STARTED`, `IN_PROGRESS`, `READY_FOR_FINAL_CONFIRMATION`, `COMPLETED`
* **Associated Entity**: `com.hyrrapp.modules.recruitment.domain.PreHireVerificationCase`
  * Case Status: `PENDING`, `IN_REVIEW`, `VERIFIED`, `REJECTED`, `WAIVED`
  * Requirement Categories: `IDENTITY`, `EDUCATION`, `EMPLOYMENT_HISTORY`, `CRIMINAL_RECORD`, `CREDIT_CHECK`, `DRUG_SCREEN`
* **Orchestration Service**: `com.hyrrapp.modules.recruitment.service.PreHireVerificationAndConfirmationService` / `PreHireVerificationAndConfirmationServiceImpl`
* **Repository**: `com.hyrrapp.modules.recruitment.repository.PreHireWorkflowRepository`

---

## 3. Transition Enforcement Mechanisms

| Domain Aggregate | Transition Enforcer | Primary Invariants Checked | Exceptions Thrown |
| :--- | :--- | :--- | :--- |
| **Job Posting** | `JobPostingStatus.canTransitionTo` & `JobLifecycleService` | Cannot un-archive directly to active; draft must be complete before publishing. | `InvalidJobStatusTransitionException` |
| **Application** | `ApplicationLifecycleEngineImpl` | Linear or validated skips; terminal state immutability; min 3-char rejection reason; candidate-only withdrawal; role check for hire. | `InvalidApplicationStatusTransitionException`, `BusinessValidationException` |
| **Interview** | `InterviewSchedulingServiceImpl` | Cannot reschedule `COMPLETED` or `CANCELLED` interviews; valid scheduling times; interviewer availability. | `InvalidInterviewStatusTransitionException` |
| **Job Offer** | `JobOfferLifecycleServiceImpl` | Eligibility check (Approved Hiring Decision); approval required before delivery; delivery required before candidate acceptance; expiration block. | `InvalidOfferStatusTransitionException`, `BusinessValidationException` |
| **Pre-Hire** | `PreHireVerificationAndConfirmationServiceImpl` | Offer must be `ACCEPTED`; all mandatory cases must be `VERIFIED` or `WAIVED`; final confirmation restricted to company administrators. | `BusinessValidationException`, `AccessDeniedException` |

