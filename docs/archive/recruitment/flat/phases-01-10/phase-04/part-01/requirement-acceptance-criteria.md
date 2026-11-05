# HirrApp — Module 04 Deliverable E: Requirement Acceptance Criteria

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 04 — Recruitment Requirements Gap Analysis & Traceability Matrix
- **Deliverable:** Deliverable E — Testable Requirement Acceptance Criteria
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, QA Lead, Senior Automation Engineer
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This document specifies formal, observable, and automated test-ready acceptance criteria for all recruitment requirements in HirrApp. In accordance with strict engineering standards, vague qualifiers ("should be fast", "must be secure", "works properly") are completely eliminated. 

Every requirement defines:
1. **Trigger Condition & Actor Context**
2. **Authoritative Input Contracts & Validation Bounds**
3. **Database State Mutations & Invariant Constraints**
4. **Expected HTTP Status Codes & Response Payloads**
5. **Edge Cases & Failure Modes (Concurrency, Duplicate Keys, Expirations)**
6. **Required Automated Verification Test Specifications**

---

## 2. Testable Acceptance Criteria by Domain

### 2.1 Candidate Application & Submission (`REQ-FUNC-001` – `REQ-FUNC-006`)

#### AC-REQ-FUNC-001: Dynamic Application Submission Validation
1. **Trigger:** Authenticated candidate (`ROLE_USER`) posts payload to `POST /api/applications`.
2. **Validation:**
   - Job posting ID must reference an existing row in `job_postings` with `status = 'ACTIVE'`, `approval_status = 'APPROVED'`, and `deadline > CURRENT_TIMESTAMP`. If closed, return HTTP 422 Unprocessable Entity.
   - Primary resume must reference a valid uploaded file in `candidate_resumes`.
   - Dynamic form answers JSON must validate against active `JobFormVersion`. Missing mandatory question answers return HTTP 400 Bad Request with field error list.
3. **Database Mutation:** Inserts row into `job_applications` with `status = 'APPLIED'`, `current_stage_id = (default applied stage ID)`, `version = 1`, and `created_at = CURRENT_TIMESTAMP`.
4. **Response:** HTTP 201 Created with JSON body containing `id`, `jobId`, `candidateId`, `status: "APPLIED"`, and `submittedAt`.
5. **Automated Verification:** `JobApplicationSubmissionIntegrationTest.testSubmitValidApplication()`, `testSubmitToClosedJobYields422()`.

---

#### AC-REQ-FUNC-002: Idempotent Submission Handling
1. **Trigger:** Candidate submits application with `Idempotency-Key: <UUIDv4>` HTTP header.
2. **Ledger Check:**
   - If header is missing, return HTTP 400 Bad Request.
   - If header exists in `job_application_submission_ledger` with `status = 'COMPLETED'`, return the cached HTTP 201 response payload within 50ms without executing persistence logic or database sequence increments.
   - If header exists with `status = 'IN_PROGRESS'`, return HTTP 409 Conflict with header `Retry-After: 5`.
3. **Concurrent Requests:** When 10 concurrent requests arrive with the identical `Idempotency-Key`, exactly 1 transaction must commit to `job_applications` and `job_application_submission_ledger`; the other 9 must receive the cached response.
4. **Automated Verification:** `JobApplicationIdempotencyTest.testConcurrentSubmissionsSameKey()`.

---

#### AC-REQ-FUNC-003: Active Application Mutual Exclusion & 180-Day Cooldown
1. **Trigger:** Candidate attempts to submit an application for a job where an application record already exists.
2. **Mutual Exclusion:**
   - If existing application has status in `('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER')`, reject immediately with HTTP 409 Conflict: `{"error": "ALREADY_APPLIED", "message": "You already have an active application for this role."}`.
3. **Reapplication Cooldown (REC-001):**
   - If existing application has status `'REJECTED'` and `updated_at > CURRENT_TIMESTAMP - INTERVAL '180 days'`, reject with HTTP 409 Conflict: `{"error": "COOLDOWN_ACTIVE", "message": "Reapplication is permitted 180 days after rejection. Cooldown expires on <Date>."}`.
   - If status is `'WITHDRAWN'` or `'REJECTED'` past 180 days, allow submission as a new independent application.
4. **Automated Verification:** `ReapplicationPolicyIntegrationTest.testActiveApplicationBlocked()`, `testCooldownEnforced()`.

---

#### AC-REQ-FUNC-004: Candidate Application Voluntary Withdrawal
1. **Trigger:** Candidate calls `PUT /api/applications/{id}/withdraw` with JSON payload `{"reason": "Accepted another offer"}`.
2. **Security & Guard:** Must assert `application.user.id == authenticatedPrincipal.id`. If not owner, return HTTP 403 Forbidden.
3. **State Guard (REC-002):** If current status is `HIRED` or `REJECTED`, return HTTP 409 Conflict: `{"error": "TERMINAL_STATE", "message": "Terminal applications cannot be withdrawn."}`.
4. **Mutations:**
   - Set `job_applications.status = 'WITHDRAWN'`, `withdrawn_at = CURRENT_TIMESTAMP`, `rejection_reason = request.reason`.
   - Automatically cancel any future scheduled interviews for this application (`status = 'CANCELLED'`).
5. **Response:** HTTP 200 OK with updated application DTO.
6. **Automated Verification:** `JobApplicationWithdrawalTest.testCandidateWithdrawsApplication()`.

---

#### AC-REQ-FUNC-005: Canonical State Machine Guards & State Invariants
1. **Trigger:** Any request to advance candidate status via `PUT /api/recruitment/workflow/transition`.
2. **Enforced State Flow (REC-002, REC-003):**
   - Valid Transitions:
     - `APPLIED` -> `SCREENING`, `REJECTED`, `WITHDRAWN`
     - `SCREENING` -> `SHORTLISTED`, `REJECTED`, `WITHDRAWN`
     - `SHORTLISTED` -> `INTERVIEW`, `REJECTED`, `WITHDRAWN`
     - `INTERVIEW` -> `OFFER`, `SHORTLISTED` (if re-evaluating), `REJECTED`, `WITHDRAWN`
     - `OFFER` -> `HIRED`, `SHORTLISTED` (if offer declined), `REJECTED`, `WITHDRAWN`
     - `HIRED` -> None (Terminal immutable)
     - `REJECTED` -> None (Terminal immutable)
     - `WITHDRAWN` -> None (Terminal immutable)
3. **Guard Failures:** Attempting an illegal transition (e.g. `APPLIED` -> `HIRED` or `REJECTED` -> `INTERVIEW`) must return HTTP 422 Unprocessable Entity with error code `INVALID_STATE_TRANSITION`.
4. **Automated Verification:** `ApplicationStateTransitionMatrixTest.testAllIllegalTransitionsRejected()`.

---

#### AC-REQ-FUNC-006: Version-Locked Optimistic Concurrency Control
1. **Trigger:** Simultaneous update requests sent to `PUT /api/applications/{id}`.
2. **Pre-condition:** Both requests read entity at `version = 1`.
3. **Execution:** Request A commits, setting `version = 2`. Request B attempts commit with WHERE condition `version = 1`.
4. **Behavior:** Request B fails with Hibernate `OptimisticLockingFailureException`. Controller intercepts and returns HTTP 409 Conflict:
   ```json
   {
     "status": 409,
     "error": "CONFLICT",
     "message": "The candidate application was updated by another user. Please refresh and retry.",
     "currentVersion": 2
   }
   ```
5. **Automated Verification:** `ApplicationConcurrencyIntegrationTest.testOptimisticLockConflictReturns409()`.

---

### 2.2 Screening, Rubrics & Tasks (`REQ-FUNC-007` – `REQ-FUNC-011`)

#### AC-REQ-FUNC-007: Recruiter Kanban Pipeline Stage Transitions
1. **Trigger:** Recruiter drags card to new column, sending `PUT /api/applications/{id}/stage` with `{"targetStageId": 5}`.
2. **Authorization:** Authenticated user must hold `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, or `ROLE_COMPANY_ADMIN`, and belong to the company owning the job posting.
3. **Mutation:** Sets `job_applications.current_stage_id = 5` and synchronizes `job_applications.status` with stage's mapped lifecycle state.
4. **Response:** HTTP 200 OK with updated card summary DTO within 100ms.
5. **Automated Verification:** `RecruiterApplicantPipelineControllerTest.testStageDragDrop()`.

---

#### AC-REQ-FUNC-008: Structured Screening Rubrics & Scoring
1. **Trigger:** Recruiter submits screening assessment via `POST /api/recruitment/screening-criteria/{criteriaId}/evaluate`.
2. **Calculations:**
   - Rubric items scored 1 to 5.
   - Weighted score = $\sum (\text{item\_score} \times \text{item\_weight}) / \sum (\text{item\_weight})$.
   - If calculated score >= `minimum_passing_score` (e.g. 70%), recommendation is `PASS`.
   - If calculated score < `minimum_passing_score`, recommendation is `FAIL`.
3. **Override Authorization:** If recommendation is `FAIL`, reviewer may override only if user holds `ROLE_RECRUITER` and provides mandatory `override_reason` text (>20 characters).
4. **Automated Verification:** `ScreeningCriteriaEvaluationTest.testWeightedScoreAndOverride()`.

---

### 2.3 Interviews, Scheduling & Scorecards (`REQ-FUNC-012` – `REQ-FUNC-017`)

#### AC-REQ-FUNC-014: Interview Double-Booking Prevention
1. **Trigger:** Recruiter schedules interview via `POST /api/interviews`.
2. **Mutual Exclusion:**
   - Query `interviews` where `interviewer_id = request.interviewerId` and `status IN ('SCHEDULED', 'RESCHEDULED')` and `(scheduled_start < request.scheduledEnd AND scheduled_end > request.scheduledStart)`.
   - If matching records exist, reject request with HTTP 409 Conflict: `{"error": "DOUBLE_BOOKING", "message": "Interviewer is already scheduled for another interview during this time slot."}`.
3. **Concurrency:** When two recruiters submit bookings for the same interviewer in overlapping slots concurrently, database serializable transaction or row lock must ensure exactly 1 succeeds and 1 receives 409.
4. **Automated Verification:** `InterviewSchedulingConflictTest.testConcurrentDoubleBookingPrevented()`.

---

#### AC-REQ-FUNC-017: Scorecard Immutability & Peer Blind Review (REC-006)
1. **Trigger:** Interviewer submits scorecard via `POST /api/interviews/{id}/evaluations`.
2. **Lockdown Mutation:** Sets `interview_evaluations.is_locked = TRUE` and `submitted_at = CURRENT_TIMESTAMP`. Subsequent PUT/DELETE requests return HTTP 403 Forbidden: `{"error": "SCORECARD_LOCKED", "message": "Submitted scorecards are immutable."}`.
3. **Blind Review Isolation:** When an interviewer requests `GET /api/interviews/{id}/evaluations`:
   - If the requesting interviewer has NOT submitted their own scorecard, return ONLY their own draft, with peer scorecards completely redacted from the payload.
   - Only after submitting their own scorecard can an interviewer view peer scores.
4. **Automated Verification:** `ScorecardBlindReviewSecurityTest.testPeerScoresHiddenUntilSubmitted()`.

---

### 2.4 Hiring Decisions & Offers (`REQ-FUNC-018` – `REQ-FUNC-023`)

#### AC-REQ-FUNC-019: Formal Hiring Decision Approvals (REC-004)
1. **Trigger:** Hiring Manager submits final hiring decision via `POST /api/recruitment/decisions`.
2. **Validation:**
   - Must assert all required interview rounds have completed scorecards with passing consensus.
   - If `decision = 'APPROVE_FOR_OFFER'`, requires `base_salary_proposed` within requisition band.
3. **Database Mutation:** Inserts row into `hiring_decisions` table with `decided_by_user_id`, `decision`, `approved_at`, and `notes`. Does NOT mutate `job_applications.status = 'HIRED'` directly (enforcing REC-005).
4. **Response:** HTTP 201 Created.
5. **Automated Verification:** `HiringDecisionApprovalTest.testFormalDecisionPersistence()`.

---

#### AC-REQ-FUNC-020: Formal Offer Package Generation
1. **Trigger:** Recruiter generates formal offer via `POST /api/offers`.
2. **Contract:**
   - `applicationId`: Valid ID in stage `OFFER_PENDING`.
   - `baseSalary`: Positive numeric value.
   - `signingBonus`: Optional numeric.
   - `equityShares`: Optional integer.
   - `expirationDays`: Integer between 1 and 30 (default 7 days).
3. **Database Mutation:** Inserts row into `job_offers` with `version = 1`, `status = 'DRAFT'`, and `expires_at = CURRENT_TIMESTAMP + request.expirationDays`.
4. **Automated Verification:** `JobOfferCreationIntegrationTest.testCreateOfferPackage()`.

---

#### AC-REQ-FUNC-023: Time-Bound Offer Expiration Engine
1. **Trigger:** Background cron job triggers `OfferExpirationScheduler.voidExpiredOffers()`.
2. **Query:** Selects all rows from `job_offers` where `status = 'OFFERED'` and `expires_at < CURRENT_TIMESTAMP`.
3. **Mutations:**
   - Sets `job_offers.status = 'EXPIRED'`.
   - Sets `job_applications.status = 'SHORTLISTED'` (or candidate communication pending).
   - Publishes `OfferExpiredEvent` to `TransactionalOutboxService`.
4. **Candidate Action:** If candidate attempts to accept an expired offer via `POST /api/offers/{id}/accept`, return HTTP 410 Gone: `{"error": "OFFER_EXPIRED", "message": "This offer has expired."}`.
5. **Automated Verification:** `OfferExpirationSchedulerTest.testExpiredOfferVoided()`.

---

### 2.5 Pre-Hire Verification & Hiring Confirmation (`REQ-FUNC-024` – `REQ-FUNC-025`)

#### AC-REQ-FUNC-025: Canonical `HIRED` State Transition (REC-005)
1. **Trigger:** Final hiring action via `POST /api/applications/{id}/confirm-hire`.
2. **Prerequisites Verification (REC-005):**
   - Candidate must have accepted formal offer (`job_offers.status = 'ACCEPTED'`).
   - Pre-hire verification must be cleared (`pre_hire_verifications.status = 'CLEARED'`).
   - If pre-hire is missing or failed, reject with HTTP 412 Precondition Failed.
3. **Atomic Mutations:**
   - Set `job_applications.status = 'HIRED'` and `hired_at = CURRENT_TIMESTAMP`.
   - Decrement `job_postings.openings_count = openings_count - 1`.
   - If `openings_count == 0`, transition `job_postings.status = 'FILLED'`.
4. **Automated Verification:** `FinalHiringConfirmationTest.testPreHireClearanceEnforcedBeforeHired()`.

---

### 2.6 Non-Functional Acceptance Criteria (`REQ-PERF-*`, `REQ-REL-*`, `REQ-SEC-*`)

#### AC-REQ-PERF-001: Pipeline Kanban P95 Response Latency
- Benchmark: 100 concurrent requests to `GET /api/applications/pipeline/{jobId}` for job posting with 1,000 active candidates.
- Metric: P95 latency must measure <= 250 milliseconds with 0 HTTP 5xx errors.

#### AC-REQ-REL-001: Transactional Outbox Atomic Publishing
- Assertion: Disabling outbound Kafka/SMTP network interfaces and triggering status transition MUST successfully commit the application status and persist a row in `outbox_events` with `status = 'PENDING'`. Upon restoring network, poller must publish and mark row `'PUBLISHED'`.

#### AC-REQ-SEC-001: Multi-Tenant Row-Level Segregation
- Assertion: Authenticated user from Company A attempting `GET /api/applications/{id}` where application belongs to Company B must receive HTTP 404 Not Found (or HTTP 403 Forbidden), with zero data leakage across tenant boundaries.

