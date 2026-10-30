# MODULE 02 — FINALIZED RECRUITMENT BUSINESS RULES

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-BIZ-RULES-02  
**Module:** Module 02 of 50 — Recruitment Decision Register & Business Rules Finalization  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED & BUSINESS RULES FINALIZED  
**Author:** Principal Software Architect, Senior Spring Boot Engineer, PostgreSQL Database Architect, Frontend Architect, Security Engineer  

---

## 1. Domain Business Rules Catalogue

This document defines the formal, immutable business rules governing all recruitment domains across HirrApp. These rules translate the decisions established in [`docs/recruitment/module-02-recruitment-decision-register.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-02-recruitment-decision-register.md) into concrete domain constraints, validation logic, service responsibilities, and tenant invariants.

---

### 1.1 Candidate Identity & Recruitment Records (RULE-ID)

* **BR-ID-001 (Canonical Candidate Identity):** The canonical candidate identity is anchored to the global user account (`users.id`). A candidate profile (`user_profiles`) extends this account with biographical, professional, and contact details. Multiple candidate accounts sharing the same verified email address or tax ID are strictly prohibited.
* **BR-ID-002 (Immutable Application Snapshot):** When a candidate submits an application, the system MUST create an immutable point-in-time snapshot of their qualifications:
  1. Selected resume document ID (`job_applications.resume_document_id`).
  2. Submitted dynamic form answers (`job_applications.form_answers_json`).
  3. Work history, education, and portfolio links at the time of submission.
  Subsequent updates to the candidate's personal profile do NOT alter submitted snapshots, preserving historical compliance auditability (OFCCP/EEOC).
* **BR-ID-003 (Dynamic Contact Synchronization):** Primary contact details (phone number, contact email, address) dynamically link to `users` and `user_profiles` so recruiters always reach active candidate endpoints.
* **BR-ID-004 (Candidate Record Ownership):** A candidate owns their profile and retains the legal right to access all candidate-visible records, download an export of submitted applications, and update biographical details at any time.
* **BR-ID-005 (Regulatory Right-to-Erasure & Tallies):** Under GDPR/CCPA erasure requests:
  1. Personal identifiers (name, email, phone, resume files) are anonymized or purged.
  2. The application submission tally in `job_application_submission_ledger` is preserved with a hashed identifier (`applicant_user_id = NULL`, `anonymized = TRUE`) to ensure recruitment metrics and compliance records remain balanced.

---

### 1.2 Application Lifecycle & Concurrency (RULE-APP)

* **BR-APP-001 (Canonical 8-State Lifecycle):** Every application MUST reside in exactly one canonical state:
  $$\text{ApplicationStatus} \in \{\text{APPLIED}, \text{SCREENING}, \text{SHORTLISTED}, \text{INTERVIEW}, \text{OFFER}, \text{HIRED}, \text{REJECTED}, \text{WITHDRAWN}\}$$
* **BR-APP-002 (Single-Writer Transition Enforcement):** Status updates MUST be processed through the centralized `RecruitmentLifecycleService`. Direct SQL mutations or bypass methods (such as `HiringManagerController.makeHiringDecision`) are prohibited.
* **BR-APP-003 (Optimistic Concurrency Protection):** All application updates MUST pass the current entity `version`. If `request.version != job_applications.version`, the transaction MUST abort with HTTP 409 Conflict.
* **BR-APP-004 (Duplicate Active Prevention):** A candidate CANNOT have more than one active application (`status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED')`) for the same job posting ID.
* **BR-APP-005 (Post-Rejection Cooldown):** Reapplication after a `REJECTED` status is blocked for **90 calendar days** from the rejection timestamp, unless explicitly re-opened by an authorized recruiter.
* **BR-APP-006 (Candidate Withdrawal):** Candidates may withdraw their active application at any point prior to final `HIRED` or `REJECTED` disposition. A candidate who withdrew may re-apply after a **24-hour cooling window** if the job remains open.

---

### 1.3 Recruitment Pipeline & Stages (RULE-PIPE)

* **BR-PIPE-001 (Hierarchical Sub-Stage Architecture):** Companies may define custom pipeline stages (`recruitment_stages`). Every custom stage MUST specify a parent `canonical_status` enum.
* **BR-PIPE-002 (Terminal Stage Lock):** Stages mapped to `HIRED`, `REJECTED`, or `WITHDRAWN` are terminal. Moving an application into a terminal stage sets `is_terminal = TRUE` and locks the candidate card from further lateral movement.
* **BR-PIPE-003 (Recruiter Assignment Boundaries):** Recruiters may only be assigned to applications belonging to companies where they hold active `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, or `ROLE_COMPANY_OWNER` memberships. Every assignment change MUST log an entry in `application_assignment_history`.
* **BR-PIPE-004 (Stage Aging & SLA Alerting):** Applications remaining in non-terminal stages longer than company SLA thresholds (default: 14 days in `APPLIED`, 7 days in `SCREENING`, 21 days in `INTERVIEW`) MUST be visually flagged as "Overdue" on the Kanban board.

---

### 1.4 Screening & Eligibility (RULE-SCR)

* **BR-SCR-001 (Structured Rubrics):** Screening criteria (`job_screening_criteria`) are versioned. Each rubric item contains a category (`TECHNICAL`, `EXPERIENCE`, `EDUCATION`, `SOFT_SKILLS`), weight, and score range (1-5).
* **BR-SCR-002 (Rubric Immutability on Assessment):** Once an assessment has been submitted against a screening criteria version, that criteria version is IMMUTABLE. Edits create a new incremented criteria version (`version = version + 1`).
* **BR-SCR-003 (Passing Score Threshold):** An application is classified as `is_qualified = TRUE` if:
  $$\text{Total Score} = \sum (\text{Item Score} \times \text{Weight}) \ge \text{Minimum Passing Score (Default: 70.0\%)}$$
* **BR-SCR-004 (Manual Override Accountability):** If a reviewer marks an unqualified candidate as passed (or vice versa), the reviewer MUST submit a mandatory override reason and possess `ROLE_RECRUITER` or `ROLE_HIRING_MANAGER` permissions.
* **BR-SCR-005 (Second Review Delegation):** A reviewer can request a second opinion by setting `is_second_review_requested = TRUE` and designating a second reviewer user ID, creating an automated review task.

---

### 1.5 Interview Planning & Scheduling (RULE-INT)

* **BR-INT-001 (Round Sequencing):** Requisitions support structured interview rounds: `HR`, `TECHNICAL`, `MANAGERIAL`, `FINAL`, and `OTHER`. A candidate must complete or waive earlier rounds before proceeding to subsequent rounds.
* **BR-INT-002 (Double-Booking Prevention Invariant):** The interview scheduling engine MUST enforce mutual exclusion. No interviewer can have overlapping interview bookings:
  $$\forall I_1, I_2 \in \text{Interviews}: (\text{Interviewer}(I_1) = \text{Interviewer}(I_2) \land I_1 \ne I_2) \implies [S_1, S_1 + D_1) \cap [S_2, S_2 + D_2) = \emptyset$$
* **BR-INT-003 (Lifecycle States):** Individual interviews transition through:
  $$\text{InterviewStatus} \in \{\text{SCHEDULED}, \text{RESCHEDULED}, \text{COMPLETED}, \text{CANCELLED}, \text{NO\_SHOW}\}$$
* **BR-INT-004 (Dynamic Meeting Links):** On scheduling confirmation, the system provisions video meeting rooms (Google Meet, Teams, Zoom). In the event of provider downtime, a secure fallback meeting room URL is generated.
* **BR-INT-005 (Calendar Failure Decoupling):** Outages with external calendar providers (Google/Outlook) MUST NOT abort local interview scheduling. Events are queued in the transactional outbox with exponential backoff retries.

---

### 1.6 Interview Evaluations & Scorecards (RULE-EVAL)

* **BR-EVAL-001 (Three-Tier Visibility Barrier):**
  1. **Candidate Exclusion:** Candidates CANNOT access scorecards, rubrics, ratings, or reviewer feedback.
  2. **Blind Review for Interviewers:** Interviewers CANNOT read evaluations submitted by peer panel members until their own evaluation for that interview is submitted.
  3. **Hiring Team Calibration:** Recruiters, Hiring Managers, and Admins can view all submitted evaluations.
* **BR-EVAL-002 (Draft Auto-Saving):** Interviewers can save evaluation drafts (`interview_evaluation_drafts`) during interviews. Drafts are private to the author and automatically overwritten on subsequent autosaves.
* **BR-EVAL-003 (Submission Immutability & Revisions):** Once submitted, an evaluation scorecard is finalized. Factual or score corrections require an append-only revision record (`interview_evaluation_revisions`) with author justification.
* **BR-EVAL-004 (Evaluation Rubric Criteria):** Evaluations require scores across Technical Competence, Communication, Problem Solving, and Culture Alignment (1-5 scale) plus an overall recommendation (`STRONG_HIRE`, `HIRE`, `NO_HIRE`, `STRONG_NO_HIRE`).

---

### 1.7 Hiring Decisions & Approvals (RULE-DEC)

* **BR-DEC-001 (Separation of Decision Roles):**
  1. *Recommendation:* Interviewers and hiring team members submit recommendations.
  2. *Decision Recording:* The Hiring Manager or Recruiter records the hiring decision (`hiring_decisions`).
  3. *Approval Sign-Off:* If the decision requires executive approval (e.g. compensation threshold, executive role), it enters `PENDING_APPROVAL` and requires sign-off from `ROLE_COMPANY_OWNER` or `ROLE_COMPANY_ADMIN`.
* **BR-DEC-002 (Override Accountability):** An executive overriding a hiring decision MUST record `is_override = TRUE`, previous decision, override actor ID, and mandatory business justification.
* **BR-DEC-003 (Decision Source of Truth):** The `hiring_decisions` table is the sole source of truth for hiring outcomes. All application status movements to `OFFER` MUST link to an approved `HiringDecision` record.

---

### 1.8 Offers & Compensation (RULE-OFR)

* **BR-OFR-001 (Relational JobOffer Model):** Formal offers MUST be persisted in a dedicated relational structure (`job_offers`) capturing base salary, equity, bonus, signing bonus, currency, benefits, expiration date, and offer letter document.
* **BR-OFR-002 (Offer Lifecycle States):**
  $$\text{OfferStatus} \in \{\text{DRAFT}, \text{PENDING\_APPROVAL}, \text{APPROVED}, \text{EXTENDED}, \text{UNDER\_NEGOTIATION}, \text{ACCEPTED}, \text{DECLINED}, \text{EXPIRED}, \text{RESCINDED}\}$$
* **BR-OFR-003 (Candidate Presentation & Security):** Candidates access their formal offer via authenticated, encrypted sessions. Sensitive compensation terms MUST NOT be exposed in unauthenticated URLs or plain emails.
* **BR-OFR-004 (Negotiation & Versioning):** Candidate counter-proposals transition the offer to `UNDER_NEGOTIATION`. Revised terms generate a new Offer Version (`version = 2`), archiving Version 1.
* **BR-OFR-005 (Offer Expiration):** Offers have a mandatory validity deadline (`expires_at`). An expired offer cannot be accepted unless the recruiter formally extends the deadline.

---

### 1.9 Final Hiring Confirmation & Onboarding Gate (RULE-HIRE)

* **BR-HIRE-001 (Strict Multi-Gate Verification for HIRED):** An application can transition to canonical `ApplicationStatus.HIRED` ONLY when:
  1. Application status is currently `OFFER`.
  2. Associated `JobOffer` record is in status `ACCEPTED`.
  3. All mandatory pre-hire verification tasks (`recruitment_task_assignments` marked `is_mandatory_for_hire`) are in status `COMPLETED`.
  4. The job requisition vacancy quota is available (`filled_positions < total_positions`).
* **BR-HIRE-002 (Reversal of HIRED):** A confirmed hire cannot be moved back to `REJECTED` or `APPLIED`. Cancelling a hire requires an authorized `HIRE_REVERSED` compliance event co-signed by `ROLE_COMPANY_OWNER`.

---

### 1.10 Notifications & Communications (RULE-NOTIF)

* **BR-NOTIF-001 (Transactional Outbox Decoupling):** All notifications (Email, In-App, WebSocket) MUST be dispatched asynchronously via domain events and the transactional outbox. A failure in email SMTP or push delivery CANNOT abort or roll back business transactions.
* **BR-NOTIF-002 (Deduplication & Quiet Hours):** Notifications enforce idempotency keys to prevent duplicate emails under network retries. Non-urgent communications honor user-configured quiet hours.
* **BR-NOTIF-003 (Rejection Notification Delay):** Rejection notices are sent after a configurable delay (default: 24 hours) to maintain a professional candidate experience and allow hiring managers to reconsider decisions.

---

### 1.11 Recruitment Analytics & Auditing (RULE-METRIC)

* **BR-METRIC-001 (Time-to-Hire Calculation):** Time-to-hire is calculated strictly as:
  $$\text{Time to Hire (Days)} = \text{Date}(\text{Offer Accepted}) - \text{Date}(\text{Application Submitted})$$
* **BR-METRIC-002 (Reopened Applications in Funnels):** If an application is reopened, historical metrics remain untouched; the reopened cycle is tracked as a distinct recruitment iteration.
* **BR-METRIC-003 (Tenant Isolation in Reporting):** Analytics exports and aggregation queries MUST strictly filter by `company_id`. Cross-tenant data leaks in reporting are classified as critical security violations.

---

### 1.12 Premium & Pro Recruitment Entitlements (RULE-ENT)

* **BR-ENT-001 (Strict Scope Limitation):** Premium/Pro capabilities apply strictly to recruitment workflows (applications, interviews, scorecards, offers, analytics). Job posting quotas and sponsored listings are outside this scope.
* **BR-ENT-002 (Backend Enforcement Point):** Entitlements MUST be enforced by the backend `EntitlementEvaluationService` and `@RequireEntitlement` aspect. Frontend UI toggles exist solely for presentation.
* **BR-ENT-003 (Non-Paywalled Core Recruitment):** Essential candidate capabilities (applying to jobs, viewing basic application status, withdrawing applications, exercising GDPR rights) and basic employer review MUST NEVER be paywalled.
* **BR-ENT-004 (Candidate Pro Capabilities):**
  * Advanced application tracking & follow-up reminders (`RECRUIT_APP_ADVANCED_ORGANIZATION`).
  * Private multi-offer comparison calculator (`RECRUIT_OFFER_COMPARISON_TOOL`).
  * Interview preparation dossier builder (`RECRUIT_INTERVIEW_PREP_DOSSIER`).
* **BR-ENT-005 (Employer / Recruiter Pro Capabilities):**
  * Structured weighted screening rubrics (`RECRUIT_STRUCTURED_SCORECARDS`).
  * Multi-tier executive approval workflows (`RECRUIT_ADVANCED_OFFER_WORKFLOW`).
  * Full funnel velocity & recruiter capacity analytics (`RECRUIT_ANALYTICS_FUNNEL`).
* **BR-ENT-006 (Downgrade Behavior):** If a company or candidate downgrades from Pro to Free, existing data (scorecards, offers, applications) remains accessible in read-only mode; creation of new Pro assets is restricted.

---

## 2. Cross-Cutting Technical Business Rules

### 2.1 Data Integrity & Concurrency Rules (TECH-DATA)
* **TECH-DATA-001 (Single Source of Truth):** `job_applications` owns candidate application status; `interviews` owns interview scheduling; `interview_evaluations` owns interviewer scorecards; `hiring_decisions` owns hiring approvals; `job_offers` owns formal compensation packages.
* **TECH-DATA-002 (Referential Integrity):** Foreign keys with `ON DELETE RESTRICT` or `ON DELETE CASCADE` must be explicitly declared in PostgreSQL migrations. Deleting a job posting MUST NOT erase immutable submission tallies in `job_application_submission_ledger`.
* **TECH-DATA-003 (Locking Strategy):**
  * Application status updates use **Optimistic Locking** (`@Version Long version`).
  * Requisition headcount decrements during final hiring use **Pessimistic Write Locking** (`findByIdForUpdate`) to prevent race conditions during concurrent hires.

### 2.2 Strict Multi-Tenant Isolation Rules (TECH-TENANT)
* **TECH-TENANT-001 (Tenant Validation):** Every recruiter, hiring manager, and interviewer API request MUST validate that the authenticated user holds an active membership in the target `company_id`.
* **TECH-TENANT-002 (Server-Side Scoping):** The server MUST NEVER trust a `companyId` provided in request bodies or query params without verifying it against the caller's authorized company list via `CompanyAccessPolicyService`.
* **TECH-TENANT-003 (Cache Key Isolation):** Redis cache keys MUST incorporate the tenant ID:
  $$\text{Key Format: } \texttt{hirr\_recruitment:}\{companyId\}\texttt{:}\{resourceType\}\texttt{:}\{resourceId\}$$

### 2.3 API Contracts & Error Standards (TECH-API)
* **TECH-API-001 (Standard Response Envelope):** All recruitment endpoints return `ApiResponse<T>`:
  ```json
  {
    "success": true,
    "message": "Operation completed successfully",
    "data": { ... }
  }
  ```
* **TECH-API-002 (Validation & Conflict Codes):**
  * Validation failure: HTTP 400 Bad Request with field error map.
  * Cooldown / Business Rule failure: HTTP 422 Unprocessable Entity with error code and context.
  * Optimistic lock collision: HTTP 409 Conflict with message "Resource has been modified by another user. Please refresh."
  * Unauthorized tenant access: HTTP 403 Forbidden.

### 2.4 Frontend UX & Interaction Rules (TECH-UI)
* **TECH-UI-001 (State Rendering Requirements):** Every recruitment screen MUST implement six explicit UI states: Loading (skeleton), Empty, Success, Validation Error, Permission Denied, and Optimistic Conflict.
* **TECH-UI-002 (Confidentiality Protection in UI):** Recruiter notes and scorecard widgets MUST be completely excluded from the candidate bundle and DOM; hiding via CSS `display: none` is strictly prohibited.
* **TECH-UI-003 (Accessibility & Responsiveness):** All recruitment dashboards and Kanban boards MUST support keyboard navigation, ARIA live regions for drag-and-drop movements, and minimum 4.5:1 text contrast.

---
*Business Rules Finalized and Formally Signed for Downstream Implementation.*

