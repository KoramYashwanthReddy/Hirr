# MODULE 01 — HIRRAPP RECRUITMENT REQUIREMENTS SPECIFICATION

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-REQ-SPEC-01  
**Module:** Module 01 of 50 — Complete Recruitment Requirements & Specification Analysis  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED  
**Author:** Principal Software Architect, Senior Spring Boot Engineer, Frontend Architect, Database Architect, QA Lead, Security Engineer, Recruitment Product Analyst  

---

## 1. Executive Summary

HirrApp is an enterprise-grade recruitment and talent acquisition platform designed to provide a transparent, audit-compliant, secure, and competitive hiring experience across candidates, recruiters, hiring managers, interviewers, and company administrators.

The HirrApp recruitment ecosystem is governed by a **fixed 50-module recruitment roadmap** structured across **six progressive phases**. Module 01 establishes the foundational requirements, domain analysis, architectural boundaries, and specification baseline across the entire recruitment lifecycle.

This specification is grounded in strict empirical inspection of the actual HirrApp repository (`careertrack-backend`), covering Spring Boot 3.x / Java 21 backend micro-services/modular packages, PostgreSQL relational persistence with Flyway/manual SQL migrations (V19 through V90), Redis caching and idempotency layers, and multi-role HTML5/CSS3/Vanilla ES6 frontend interfaces (`/app/recruiter`, `/app/interviewer`, `/app/hiring-manager`, `/app/company-admin`, `/app/company-owner`, `/app/user`).

---

## 2. Strict Product Scope & Governance Boundaries

### 2.1 In-Scope Recruitment Lifecycle
The recruitment platform encompasses the following end-to-end capabilities:
1. **Candidate Identity & Profile Ownership:** Candidate profile versioning, resume attachment, application kits, consent, data export, withdrawal rights, and GDPR/CCPA data governance.
2. **Application Submission & Ingestion:** Dynamic job application form answering, resume binding, submission idempotency (`Idempotency-Key`), durable submission ledgering, and duplicate detection.
3. **Application Tracking & Pipeline Management:** Canonical multi-state machine (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`), customizable company stages, recruiter assignment, and stage movement audit.
4. **Candidate Screening & Qualification:** Configurable job screening criteria, weighted rubrics, candidate qualification evaluation, reviewer delegation, and automated SLA tracking.
5. **Interview Planning & Scheduling:** Multi-round sequencing (HR, Technical, Managerial, Final), interviewer panel assignment, calendar slot locking, Google/Outlook sync, video link provisioning, rescheduling, cancellations, and double-booking prevention.
6. **Interview Evaluation & Scorecards:** Structured competency rubrics (1-5 scales, technical/communication/cultural scores), blind evaluation safeguards, draft auto-saving, recommendation capture, and confidential interviewer feedback.
7. **Collaborative Hiring Decisions & Approvals:** Multi-stakeholder recommendation collation, tiered company approval workflows (Owner, Admin, Hiring Manager), override accountability, and audit logging.
8. **Offer Generation & Pre-Hire Management:** Compensation structuring, multi-level offer approvals, secure candidate presentation, candidate counter-proposal/negotiation tracking, acceptance, expiration, and pre-hire credential verification.
9. **Candidate & Recruiter Communications:** Asynchronous email dispatch, in-app notifications, WebSocket push events, candidate rejection reasons, and interview schedule notifications.
10. **Recruitment Analytics & Reporting:** Funnel conversion rates, stage aging, time-to-hire metrics, recruiter workload balancing, and exportable CSV/PDF summaries.
11. **Premium & Pro Recruitment Entitlements:** Plan-aware recruitment capabilities (advanced candidate application trackers, interview prep dossiers, private offer comparison workspaces, recruiter bulk actions, and deep pipeline analytics).

### 2.2 Strict Out-of-Scope Exclusions
* **Job Posting & Requisition Publishing Quotas:** Job advertisement limits, sponsored listings, job promotion pricing, and company listing tiers belong strictly to the separate HirrApp Jobs Roadmap and are excluded from this recruitment scope.
* **Payment Processing & Gateway Operations:** Stripe/Razorpay payment gateway checkouts and invoice generation belong to the core Billing Platform and are consumed strictly via zero-trust entitlement tokens.
* **Automated AI-Only Hiring Decisions:** Black-box automated candidate rejections or unexplainable autonomous hiring are strictly prohibited to comply with global fair hiring and anti-bias regulations.

---

## 3. User Roles & Access Control Personas

| Role Identifier | Description & Recruitment Domain Authority | UI Context |
| :--- | :--- | :--- |
| `ROLE_USER` (Candidate) | Applies to jobs, manages submitted applications, tracks candidate-visible status timeline, books/confirms interview slots, views offer letters, negotiates terms, or withdraws applications. Cannot view confidential notes, peer candidate details, or internal scorecards. | `/app/user/applications/`, `/app/user/interviews/` |
| `ROLE_RECRUITER` | Screens applications, moves candidates across pipeline stages, schedules interviews, assigns reviewers, submits candidate evaluations, drafts offers, and communicates with candidates within authorized companies. | `/app/recruiter/` |
| `ROLE_HIRING_MANAGER` | Reviews shortlisted candidates, coordinates department interview panels, reviews consolidated scorecards, makes formal hiring decisions, and requests compensation approvals. | `/app/hiring-manager/` |
| `ROLE_INTERVIEWER` | Reviews assigned candidate interview dossier, conducts interviews, takes interview notes, and submits structured evaluation scorecards. Restricted from seeing unassigned interviews or peer scorecards before submission. | `/app/interviewer/` |
| `ROLE_COMPANY_ADMIN` | Configures company recruitment stages, screening criteria, recruiter assignments, hiring approval policies, and views company-wide recruitment funnel analytics. | `/app/company-admin/` |
| `ROLE_COMPANY_OWNER` | Ultimate company tenant authority: approves executive hires, configures recruiter seat allocations, approves compensation packages, and overrides hiring decisions. | `/app/company-owner/recruitment/` |
| `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | Global platform governance, tenant isolation audits, system-wide SLA monitoring, cross-company compliance investigation, and regulatory right-to-erasure processing. | `/app/admin/`, `/app/superadmin/` |

---

## 4. Functional Requirements Specification

### 4.1 Candidate Applications & Tracking (Phase 1)
* **REQ-FUNC-001 (Application Submission):** The platform MUST allow authenticated candidates to submit an application for an active, approved, and unexpired job posting. It MUST validate mandatory dynamic form questions and require a primary resume.
* **REQ-FUNC-002 (Submission Idempotency):** Submissions MUST support an `Idempotency-Key` header and durable ledger (`job_application_submission_ledger`) to prevent double-charging or duplicate application creation under network retries.
* **REQ-FUNC-003 (Duplicate Active Prevention):** The backend MUST reject concurrent or subsequent applications for the same job listing if an application exists in an active status (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`).
* **REQ-FUNC-004 (Candidate Withdrawal):** Candidates MUST retain the right to withdraw their active application at any point prior to final `HIRED` or `REJECTED` termination, logging withdrawal timestamps and reasons.
* **REQ-FUNC-005 (Application Lifecycle State Machine):** The system MUST enforce single-writer, validated transitions between canonical states: `APPLIED` -> `SCREENING` -> `SHORTLISTED` -> `INTERVIEW` -> `OFFER` -> `HIRED` (or terminal `REJECTED` / `WITHDRAWN`).
* **REQ-FUNC-006 (Optimistic Concurrency Control):** All updates to `job_applications` MUST evaluate an entity `version` column to prevent lost updates during simultaneous recruiter reviews.

### 4.2 Candidate Screening & Talent Pipelines (Phase 2)
* **REQ-FUNC-007 (Pipeline Kanban Board):** Recruiters MUST be able to view and manage candidates organized by customizable pipeline stages, supporting filtering by job, assigned recruiter, and search query.
* **REQ-FUNC-008 (Stage Configuration):** Companies MUST be able to define company-specific recruitment stages (`recruitment_stages`) with custom display names, orders, and color codes while maintaining backward compatibility with platform defaults.
* **REQ-FUNC-009 (Structured Screening Rubrics):** Hiring teams MUST be able to associate versioned screening criteria (`job_screening_criteria`) and weighted rubric items (`job_screening_criterion_items`) with specific job postings.
* **REQ-FUNC-010 (Collaborative Screening Assessment):** Reviewers MUST record structured assessments (`application_screening_assessments`) scoring individual items to calculate an aggregate score and produce a pass/fail recommendation.
* **REQ-FUNC-011 (Recruitment Task Management):** Recruiters and hiring managers MUST be able to create, assign, and track SLA due dates for recruitment tasks (`recruitment_task_assignments`) such as resume reviews, background checks, and reference validations.

### 4.3 Interview Planning & Calendar Operations (Phase 3)
* **REQ-FUNC-012 (Multi-Round Planning):** Recruiters MUST be able to configure distinct interview rounds (`HR`, `TECHNICAL`, `MANAGERIAL`, `FINAL`, `OTHER`) with specific duration, platform, and required focus areas.
* **REQ-FUNC-013 (Interviewer Panel Assignment):** Recruiters MUST assign a primary interviewer and optional panel interviewers to an interview session, verifying calendar availability and role authorization.
* **REQ-FUNC-014 (Double-Booking Prevention):** The scheduling engine MUST enforce mutual exclusion: an interviewer CANNOT be scheduled for overlapping sessions across different candidates.
* **REQ-FUNC-015 (Meeting Provisioning):** The system MUST automatically generate dynamic video meeting links (Google Meet, Microsoft Teams, Zoom) upon schedule confirmation.
* **REQ-FUNC-016 (Lifecycle & Rescheduling):** Interviews MUST support transition tracking (`SCHEDULED`, `RESCHEDULED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`) with complete historical transition logging (`interview_status_history`).

### 4.4 Interview Evaluation & Scorecards (Phase 4)
* **REQ-FUNC-017 (Standardized Scorecards):** Interviewers MUST evaluate candidates across technical competence, communication, problem solving, and cultural alignment using 1-5 rating scales and qualitative feedback.
* **REQ-FUNC-018 (Blind Evaluation Safeguard):** Interviewers MUST NOT be able to view evaluations submitted by other panel members until their own evaluation for the given interview is finalized and submitted.
* **REQ-FUNC-019 (Scorecard Confidentiality):** All detailed interviewer evaluations MUST remain strictly confidential within the authorized company hiring team and MUST NEVER be leaked to candidate-facing APIs.
* **REQ-FUNC-020 (Evaluation Draft Auto-Save):** The platform MUST support draft evaluation persistence (`interview_evaluation_drafts`) to prevent loss of notes during long technical sessions.

### 4.5 Collaborative Hiring Decisions, Approvals & Offers (Phase 5)
* **REQ-FUNC-021 (Collaborative Decision Recording):** Hiring decisions (`hiring_decisions`) MUST record recommendations (`HIRE`, `NO_HIRE`, `STRONG_HIRE`), rationale, and collaborative consensus across reviewers.
* **REQ-FUNC-022 (Tiered Hiring Approvals):** Hiring decisions requiring company approval MUST enter `PENDING_APPROVAL` status and require formal sign-off by a Company Owner, Admin, or designated executive.
* **REQ-FUNC-023 (Decision Override Accountability):** If an executive or owner overrides a hiring manager's recommendation, the system MUST record the override flag, previous decision, override actor ID, and mandatory business justification.
* **REQ-FUNC-024 (Formal Offer Workflow):** Approved hiring recommendations MUST trigger the creation of a formal Offer document containing compensation terms, equity, benefits, and expiration date.
* **REQ-FUNC-025 (Candidate Offer Presentation & Negotiation):** Candidates MUST receive secure access to review, accept, decline, or submit structured counter-proposals on formal offers.
* **REQ-FUNC-026 (Authoritative HIRED Transition):** Transition of an application to canonical `HIRED` status MUST occur ONLY when an offer is formally accepted AND all pre-hire verifications are certified complete.

### 4.6 Communications, Analytics, Privacy & Entitlements (Phase 6)
* **REQ-FUNC-027 (Transactional Notification Decoupling):** Notification dispatch (email, in-app, WebSocket) MUST be asynchronously decoupled via domain events and transactional outbox; a failure in email delivery MUST NOT abort committed recruitment actions.
* **REQ-FUNC-028 (Recruitment Funnel Analytics):** The platform MUST generate real-time metrics for total applications, screening velocity, stage-by-stage drop-off, offer acceptance rate, and average time-to-hire.
* **REQ-FUNC-029 (Candidate Privacy & GDPR Erasure):** Candidates MUST be able to request data export or account erasure. If an erasure request is executed, personal recruitment records MUST be redacted or anonymized while preserving immutable compliance submission tallies.
* **REQ-FUNC-030 (Premium/Pro Entitlement Gating):** Candidate and recruiter Premium/Pro features MUST be validated on the backend via the centralized `EntitlementEvaluationService` and `@RequireEntitlement` security annotations.

---

## 5. Non-Functional Requirements Specification

### 5.1 Performance & Latency (REQ-PERF)
* **REQ-PERF-001 (Pipeline Board Load Time):** The recruitment pipeline board API (`/api/recruitment/pipeline/board`) MUST return within **300ms** at the 95th percentile for job postings with up to 1,000 active candidates.
* **REQ-PERF-002 (Application Submission Throughput):** The application ingestion endpoint MUST sustain at least **250 submissions per second** without thread starvation or database connection pool exhaustion.
* **REQ-PERF-003 (Search Query Latency):** Candidate and application search queries MUST execute in under **150ms** utilizing indexed relational columns and read-optimized projections.

### 5.2 Reliability & Fault Tolerance (REQ-REL)
* **REQ-REL-001 (Transactional Outbox Pattern):** All recruitment domain events (`APPLICATION_CREATED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_SCHEDULED`, `OFFER_ACCEPTED`) MUST be committed to a transactional outbox table in the same transaction as the entity state change.
* **REQ-REL-002 (Idempotent Event Consumption):** Event listeners (notifications, analytics, external integrations) MUST maintain an idempotency ledger to discard duplicate events safely.
* **REQ-REL-003 (Calendar Failure Isolation):** Outages in external calendar providers (Google Calendar, Outlook) MUST be handled gracefully with automatic retry queues and manual re-synchronization triggers without cancelling the internal interview record.

### 5.3 Security, Privacy & Tenant Isolation (REQ-SEC)
* **REQ-SEC-001 (Strict Multi-Tenant Isolation):** Every recruiter, hiring manager, and interviewer query MUST strictly enforce `company_id` boundaries derived from verified user memberships. Cross-tenant access MUST trigger an immediate HTTP 403 Forbidden and audit alarm.
* **REQ-SEC-002 (Candidate Confidentiality Barrier):** Candidate-facing endpoints MUST NEVER return internal recruiter notes, screening rubrics, interviewer scorecards, or peer applicant records.
* **REQ-SEC-003 (Resource-Level Authorization):** Ownership checks MUST be performed at the service layer for every mutating action (e.g., verifying that an interviewer is actually assigned to an interview before allowing evaluation submission).

### 5.4 Operational & Audit Observability (REQ-OPS)
* **REQ-OPS-001 (Comprehensive Audit Trail):** Every status change, assignment change, evaluation submission, hiring decision, and offer revision MUST be logged to immutable audit history tables (`application_status_history`, `application_assignment_history`, `super_admin_audit_logs`).
* **REQ-OPS-002 (SLA & Aging Alerting):** The platform MUST monitor candidates stagnating in pipeline stages beyond configurable company thresholds and surface overdue alerts to recruiters.

---

## 6. Premium & Pro Recruitment Entitlement Architecture

Entitlements MUST be enforced through the backend `EntitlementEvaluationService` and `@RequireEntitlement` aspect. Frontend UI toggles serve purely for UX presentation.

| Feature Area | Candidate Plan Scope | Recruiter / Employer Plan Scope | Backend Entitlement Key |
| :--- | :--- | :--- | :--- |
| **Application Organization** | Pro: Custom application tags, status alerts, follow-up reminders. | Free: Standard list view.<br/>Pro: Saved custom views, pipeline filtering. | `RECRUIT_APP_ADVANCED_ORGANIZATION` |
| **Interview Preparation** | Pro: AI-generated role prep dossiers, key focus areas, mock question generator. | Free: Standard schedule view.<br/>Pro: Interviewer dossier builder & team alignment templates. | `RECRUIT_INTERVIEW_PREP_DOSSIER` |
| **Scorecards & Rubrics** | Not applicable (Candidate cannot access scorecards). | Free: Default 1-5 text feedback.<br/>Pro: Structured weighted criteria, competency rubrics, multi-reviewer scoring. | `RECRUIT_STRUCTURED_SCORECARDS` |
| **Offer Workflows** | Pro: Private multi-offer comparison tool, compensation benchmark insights. | Free: Basic offer letter generation.<br/>Pro: Multi-tier approval workflows, counter-offer versioning, e-signature tracking. | `RECRUIT_ADVANCED_OFFER_WORKFLOW` |
| **Recruitment Analytics** | Pro: Personal application response rate insights. | Free: Basic candidate count.<br/>Pro: Time-to-hire funnel, recruiter workload metrics, pipeline velocity reports. | `RECRUIT_ANALYTICS_FUNNEL` |

---

## 7. Assumptions & Limitations

1. **Monolith with Microservices Readiness:** The platform currently operates as a modular Spring Boot monolith with domain-driven package boundaries. All recruitment capabilities must maintain single-writer ownership to enable seamless future microservice extraction.
2. **PostgreSQL Relational Persistence:** PostgreSQL is the single source of truth. Port 5432 safety guards must be respected; tests run against isolated in-memory H2 (PostgreSQL mode) or isolated test containers.
3. **No External Paid Job Board Dependencies:** Recruitment processes originate from HirrApp direct job listings or candidate portal applications; external board syndication is isolated to ATS integration gateways.
4. **Legal Compliance Baseline:** The platform must comply with standard employment data retention rules (e.g. EEOC 1-year compliance retention for US candidates, GDPR 6-month default retention in EU unless consent is extended).

---
*Signed and Approved for Baseline Execution:*  
**HirrApp Architecture Review Board — Module 01 Final Specification**

