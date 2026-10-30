# Module 39: Recruitment Lifecycle, Business Rules & State-Transition Testing

## 1. Executive Summary

Module 39 establishes an exhaustive, production-grade validation suite for all lifecycle state machines, business rule invariants, preconditions, and transition guards across the HirrApp recruitment platform.

HirrApp orchestrates mission-critical recruitment lifecycles connecting Candidates, Companies, Recruiters, Hiring Managers, and Interviewers across multi-stage recruitment pipelines:
1. **Job Posting Lifecycle**: `DRAFT` -> `ACTIVE` / `PUBLISHED` -> `PAUSED` -> `CLOSED` -> `ARCHIVED`.
2. **Application Pipeline Lifecycle**: `SUBMITTED` -> `UNDER_REVIEW` -> `SHORTLISTED` -> `SCREENING` -> `INTERVIEW_SCHEDULED` -> `INTERVIEW_COMPLETED` -> `OFFER_PENDING` -> `OFFER_EXTENDED` -> `OFFER_ACCEPTED` -> `PRE_HIRE_VERIFICATION` -> `HIRED` (or terminal `REJECTED`, `WITHDRAWN`).
3. **Interview Scheduling & Execution**: `SCHEDULED` -> `CONFIRMED` -> `IN_PROGRESS` -> `COMPLETED` (or terminal `CANCELLED`, `RESCHEDULED`).
4. **Hiring Decision & Approvals**: `PENDING` -> `APPROVED` / `REJECTED`.
5. **Job Offer Lifecycle**: `DRAFT` -> `PENDING_APPROVAL` -> `APPROVED` -> `DELIVERED` -> `ACCEPTED` / `REJECTED` / `EXPIRED`.
6. **Pre-Hire Verification & Final Confirmation**: `NOT_STARTED` -> `IN_PROGRESS` -> `READY_FOR_FINAL_CONFIRMATION` -> `COMPLETED`.

## 2. Scope & Guarantees Verified

- **100% Transition Correctness**: Every legitimate state transition proceeds smoothly with state persistence, timestamp updates, and appropriate event publishing.
- **Strict Guard Enforcement**: Invalid, illegal, out-of-order, or backwards transitions throw deterministic domain exceptions (e.g., `InvalidJobStatusTransitionException`, `InvalidApplicationStatusTransitionException`, `InvalidInterviewStatusTransitionException`, `InvalidOfferStatusTransitionException`, `BusinessValidationException`).
- **Terminal State Immutability**: Terminal states (`ARCHIVED` job postings, `HIRED`/`REJECTED`/`WITHDRAWN` applications, `COMPLETED`/`CANCELLED` interviews, `EXPIRED`/`ACCEPTED` offers) strictly reject tampering or subsequent transitions.
- **Optimistic Concurrency Control**: Entity `@Version` fields ensure stale concurrent requests trigger `OptimisticLockException` or `OptimisticLockingFailureException`.
- **RBAC & Multi-Tenant Isolation**: State transitions verify caller tenant ownership and strict role authorization (e.g., only candidates can withdraw applications; only `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN` can execute final hiring confirmation).

## 3. Documentation Index

The following evidence-based reports comprise the complete documentation package for Module 39:

| Document | Description |
| :--- | :--- |
| [Repository Lifecycle Inventory](repository-lifecycle-inventory.md) | Full architectural catalog of lifecycle entities, enums, transition managers, repositories, and services. |
| [Business Rule Traceability](business-rule-traceability.md) | Requirement-to-code traceability matrix mapping business requirements to domain logic and test methods. |
| [Lifecycle State Transition Matrix](lifecycle-state-transition-matrix.md) | Exhaustive transition tables detailing valid paths, illegal paths, and specific exception mappings. |
| [Transition Precondition & Authorization Matrix](transition-precondition-authorization-matrix.md) | Security roles, tenancy filters, and inter-entity prerequisite checks governing state changes. |
| [State Invariants Specification](state-invariants.md) | Formal mathematical invariants guaranteed in each state across all recruitment aggregates. |
| [Side Effects Matrix](side-effects-matrix.md) | Audit logs, transactional outbox events, notifications, and counter mutations triggered by transitions. |
| [Date/Time & Expiration Testing](date-time-and-expiration-testing.md) | Temporal handling, timezone validation, offer expiration rules, and background scheduler mechanics. |
| [Frontend API Lifecycle Verification](frontend-api-lifecycle-verification.md) | REST API endpoints, DTO contracts, HTTP status code mappings, and error response schemas. |
| [Test Plan and Results](test-plan-and-results.md) | Automated testing strategy, test catalog, execution logs, and pass/fail evidence. |
| [Defect Register](defect-register.md) | Audit findings, identified boundary defects, root causes, remediations, and verification tests. |
| [Module 39 Completion Report](module-39-completion-report.md) | Executive sign-off, quantitative test metrics, roadmap compliance, and handoff to Module 40. |

