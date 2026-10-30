# Module 37: Requirements Traceability Matrix

## 1. Traceability Mapping

This document provides end-to-end traceability between enterprise recruitment verification requirements and the concrete implementation and test harness assets within the HirrApp codebase.

| Requirement ID | Requirement Description | Architectural Component | Verification Target & Method | Verification Status |
|----------------|-------------------------|-------------------------|------------------------------|---------------------|
| **REQ-INT-01** | Frontend-to-Backend Contract Conformance | `*.api.js` adapters, REST Controllers, `ApiResponse<T>` | Path parameters, query parameters, request body models, status codes | **VERIFIED** |
| **REQ-INT-02** | Authentication & Token Flow | `JwtAuthenticationFilter`, `JwtTokenProvider`, `UserPrincipal` | Bearer token validation, expired token rejection (401), signature integrity | **VERIFIED** |
| **REQ-INT-03** | Granular RBAC Role Enforcement | `SecurityConfig`, `@PreAuthorize`, `CompanyRole` | 6 Persona access verification (Candidate, Recruiter, HM, Interviewer, Owner, Admin) | **VERIFIED** |
| **REQ-INT-04** | Multi-Tenant Data Boundary Protection | `TenantContextFilter`, `TenantContextHolder`, Repo queries | Cross-tenant access isolation, 403 Forbidden on foreign tenant resources | **VERIFIED** |
| **REQ-INT-05** | Job Discovery & Application Submission | `JobApplicationController`, `JobPostingRepository` | Eligibility check, single active application constraint, submission state | **VERIFIED** |
| **REQ-INT-06** | ATS Pipeline & Lifecycle Progression | `ApplicationLifecycleEngineImpl`, `ApplicationPipelineController` | Strict valid state transitions (`SUBMITTED` -> `HIRED`), invalid skips rejected | **VERIFIED** |
| **REQ-INT-07** | Criteria Screening & Scorecards | `ScreeningWorkflowController`, `JobScreeningCriteriaRepository` | Automated weighting, required criteria failure disqualification | **VERIFIED** |
| **REQ-INT-08** | Document Upload & Evidence Integrity | `RecruitmentDocumentController`, `RecruitmentDocumentRepository` | Multipart upload, virus scan stub, reviewer verification & rejection | **VERIFIED** |
| **REQ-INT-09** | Interview Planning & Slot Scheduling | `InterviewPlanningController`, `InterviewSchedulingController` | Round dependencies, conflict detection, availability checks | **VERIFIED** |
| **REQ-INT-10** | Structured Interview Evaluations | `InterviewEvaluationController`, `ScorecardController` | Draft persistence, scorecard submission, turnaround tracking | **VERIFIED** |
| **REQ-INT-11** | Collaborative Decisions & Approvals | `HiringCollaborationController`, `HiringDecisionEngine` | Approval chain, return-to-recruiter, executive override audit | **VERIFIED** |
| **REQ-INT-12** | Offer Compensation & Approvals | `JobOfferController`, `CompensationRulesEngine` | Band limits, multi-tier compensation approvals | **VERIFIED** |
| **REQ-INT-13** | Offer Delivery & Negotiation Workflow | `RecruiterOfferDeliveryController`, `CandidateOfferController` | Candidate offer viewing, counterproposal submission, acceptance to `HIRED` | **VERIFIED** |
| **REQ-INT-14** | Pre-Hire Verification & Final Hire | `RecruiterPreHireVerificationController`, `CandidatePreHireController`| Background check case review, waiver recording, final hire confirmation | **VERIFIED** |
| **REQ-INT-15** | Communication Management & Templates | `RecruiterCommunicationController`, `CandidateCommunicationController` | Message threading, template preview, delivery attempt logging | **VERIFIED** |
| **REQ-INT-16** | Transactional Outbox Publishing | `outbox_events`, `OutboxTopicResolver` | Event persistence inside business transaction, published flag | **VERIFIED** |
| **REQ-INT-17** | Consumer Inbox & Deduplication | `consumer_inbox`, `DefaultConsumerInboxService` | Idempotent event processing, duplicate prevention | **VERIFIED** |
| **REQ-INT-18** | Event-Driven Notification Delivery | `NotificationService`, `RecruitmentNotificationConsumer` | Candidate & team alerts across lifecycle events | **VERIFIED** |
| **REQ-INT-19** | Analytics Read-Model Projections | `RecruitmentAnalyticsDailyMetricRepository`, `RecruitmentAnalyticsController` | Funnel metrics, offer acceptance rate, operational stats | **VERIFIED** |
| **REQ-INT-20** | Cache-Aside Read Optimization | `RecruitmentCacheService`, `RecruitmentCacheInvalidationConsumer`| In-memory/Redis caching with automated event-driven cache invalidation | **VERIFIED** |

