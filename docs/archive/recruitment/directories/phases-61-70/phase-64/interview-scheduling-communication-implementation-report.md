# MODULE 64 IMPLEMENTATION REPORT: ADVANCED INTERVIEW SCHEDULING, CANDIDATE COMMUNICATION & SUBSCRIPTION ENTITLEMENT MANAGEMENT

**Platform:** HirrApp Enterprise Recruitment & ATS Platform  
**Architecture:** Java 21 / Spring Boot 3 / PostgreSQL 18 / Redis / Spring Security (JWT) / Vanilla JavaScript (ES Modules)  
**Module Identifier:** Module 64  
**Status:** Certified & Production Ready  
**Verification Date:** 2026-10-30  

---

## 1. Executive Summary

Module 64 introduces an enterprise-grade **Advanced Interview Scheduling, Candidate Communication, and Subscription Entitlement Management System** to HirrApp. Built as a direct extension to the core recruitment pipeline (Modules 20, 21, 22, 28, 34) and centralized billing/subscription architecture (Modules 56–60), this module delivers:

1. **Multi-Round & Multi-Interviewer Scheduling Engine:**
   - Panel scheduling support with arbitrary interviewer rosters (`interviewerIds`).
   - Automated conflict detection across candidate availability, recruiter calendars, and interviewer obligations.
   - Dynamic intelligent slot recommendation using working hours and round duration calculations.
   - Time-zone normalization and validation with complete candidate local time conversion and IANA zone support.
2. **Rescheduling & Cancellation Governance:**
   - Multi-stage rescheduling tracking with automated `reschedule_count` counters and `last_rescheduled_at` audit timestamps.
   - Idempotent cancellation workflows with bidirectional calendar event teardown.
   - Strict candidate privacy boundaries: private interviewer notes, evaluation criteria, and panel preparation directives are permanently withheld from candidate-facing views while remaining intact for authorized company hiring teams.
3. **Calendar Synchronization & Event Propagation:**
   - Deep integration with Module 22 (`CalendarIntegrationService`, `InterviewCalendarEventListener`).
   - Reactive domain event publishing (`InterviewScheduledEvent`, `InterviewRescheduledEvent`, `InterviewCancelledEvent`) dispatched after transaction commit.
   - External calendar provider synchronization (Google Calendar, Outlook) with webhook deduplication.
4. **Candidate Communication Lifecycle Management:**
   - Integrated with Module 28 (`RecruitmentCommunicationService`) and Module 34 (`NotificationService`).
   - Domain-event-driven candidate invitations, confirmation emails, rescheduling alerts, and cancellation notices.
   - System-default templates and customizable branded communication templates (`RecruitmentTemplateEngine`).
   - Automated interview reminder notifications with delivery deduplication.
5. **Centralized Subscription Integration (Modules 56–60):**
   - 6 registered feature catalog keys in `billing_feature_catalog`.
   - Monthly scheduled interview usage metric (`company.interviews.scheduled`) tracked in `billing_usage_metrics`.
   - Granular capability matrices configured for Plan 8 (Employer Starter) and Plan 9 (Employer Enterprise).
   - Server-side enforcement using `EntitlementEvaluationService` and transactional usage metering via `UsageMeteringService`.

---

## 2. Subscription Feature Catalog & Plan Capabilities (Modules 56–60 Integration)

The module integrates directly into `billing_feature_catalog`, `billing_plan_capabilities`, and `billing_usage_metrics` without parallel or bypass mechanisms.

### 2.1 Feature Catalog Registration

| Feature Key | Category | Feature Name | Description | Value Type |
|---|---|---|---|---|
| `interview.scheduling.conflict_detection` | `INTERVIEW_SCHEDULING` | Interview Conflict Detection | Real-time calendar conflict detection and intelligent slot suggestion | `BOOLEAN` |
| `interview.scheduling.custom_timezones` | `INTERVIEW_SCHEDULING` | Custom Timezone Scheduling | Schedule interviews across candidate and interviewer local time zones | `BOOLEAN` |
| `interview.scheduling.multi_interviewer` | `INTERVIEW_SCHEDULING` | Multi-Interviewer Panel Scheduling | Schedule interview panels with multiple interviewers simultaneously | `BOOLEAN` |
| `interview.communication.custom_templates` | `RECRUITMENT_COMMUNICATION` | Branded Communication Templates | Custom email/communication templates for candidate interview invitations | `BOOLEAN` |
| `interview.communication.automated_reminders` | `RECRUITMENT_COMMUNICATION` | Automated Interview Reminders | Automated pre-interview reminder notifications to candidates | `BOOLEAN` |
| `interview.scheduling.monthly_scheduled_limit` | `INTERVIEW_SCHEDULING` | Monthly Scheduled Interview Limit | Maximum number of candidate interviews scheduled per billing cycle | `NUMERIC` |

### 2.2 Billing Usage Metric Registration

* **Metric Key:** `company.interviews.scheduled`
* **Display Name:** Scheduled Candidate Interviews
* **Measurement Unit:** `interviews`
* **Metric Type:** `COUNTER`
* **Aggregation Method:** `SUM`
* **Quota Limited:** `true`
* **Billable:** `true`
* **Status:** `ACTIVE`

### 2.3 Subscription Tier Capabilities Matrix

| Subscription Plan | Plan ID | Conflict Detection | Custom Timezones | Multi-Interviewer Panels | Custom Templates | Automated Reminders | Monthly Scheduled Quota |
|---|---|---|---|---|---|---|---|
| **Employer Starter** | Plan 8 | `true` | `false` (UTC/GMT only) | `false` (Single interviewer) | `false` (System default) | `false` | 50 interviews/mo |
| **Employer Enterprise** | Plan 9 | `true` | `true` | `true` | `true` | `true` | Unlimited (Quota: 999999) |

---

## 3. Database Schema & Migration Architecture

Applied migration script: `src/main/resources/db/manual/V125_1__advanced_interview_scheduling_and_communication_entitlements.sql` against PostgreSQL database `HyrrApp` and synchronized with `schema.sql`.

### 3.1 Schema Enhancements

1. **`interviews` Table Enhancements:**
   ```sql
   ALTER TABLE interviews
       ADD COLUMN IF NOT EXISTS reschedule_count INTEGER NOT NULL DEFAULT 0,
       ADD COLUMN IF NOT EXISTS last_rescheduled_at TIMESTAMP WITH TIME ZONE;

   CREATE INDEX IF NOT EXISTS idx_interviews_reschedule_count
       ON interviews(company_id, reschedule_count);
   ```

2. **`billing_usage_metrics` Table Upsert:**
   ```sql
   INSERT INTO billing_usage_metrics (
       metric_key, display_name, measurement_unit, metric_type,
       aggregation_method, is_quota_limited, is_billable, status,
       created_at, updated_at
   ) VALUES (
       'company.interviews.scheduled', 'Scheduled Candidate Interviews', 'interviews', 'COUNTER',
       'SUM', TRUE, TRUE, 'ACTIVE',
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
   ) ON CONFLICT (metric_key) DO UPDATE SET
       display_name = EXCLUDED.display_name,
       is_quota_limited = EXCLUDED.is_quota_limited,
       updated_at = CURRENT_TIMESTAMP;
   ```

3. **`billing_feature_catalog` Registration:**
   - 6 keys registered with standard categories `INTERVIEW_SCHEDULING` and `RECRUITMENT_COMMUNICATION`.

4. **`billing_plan_capabilities` Entitlement Configurations:**
   - Explicitly mapped for Plan 8 (Starter) and Plan 9 (Enterprise) matching feature keys and quota limits.

---

## 4. Backend Architecture & Key Implementations

### 4.1 Interview Scheduling Engine (`InterviewSchedulingServiceImpl`)
Located at `com.hyrrapp.modules.interview.service.impl.InterviewSchedulingServiceImpl`:
- **Panel Scheduling & Multi-Interviewer Gating:**
  Accepts `List<Long> interviewerIds` in `ScheduleInterviewRequest`. When panel size > 1, verifies `interview.scheduling.multi_interviewer` entitlement. Automatically provisions `InterviewInterviewer` records for all assigned panel members.
- **Timezone Normalization & Entitlement Enforcement:**
  Validates candidate and company time zones using `InterviewTimezoneService`. When non-standard time zones (non-UTC/GMT) are requested, verifies `interview.scheduling.custom_timezones`.
- **Intelligent Conflict Detection & Slot Recommendation:**
  When scheduling or checking availability, validates `interview.scheduling.conflict_detection`. Leverages `InterviewConflictDetectionService` to verify that neither the candidate nor any assigned interviewer has an overlapping commitment. Recommends viable interview slots based on company operating hours.
- **Quota Metering Enforcement:**
  Evaluates `interview.scheduling.monthly_scheduled_limit` quota. Upon successful creation, invokes `UsageMeteringService.recordUsage` for metric `company.interviews.scheduled`.
- **Rescheduling Telemetry:**
  On `rescheduleInterview(...)`, increments `rescheduleCount`, updates `lastRescheduledAt = Instant.now()`, clears previous calendar references, and publishes `InterviewRescheduledEvent`.
- **Candidate Privacy Boundary Enforcement:**
  In `getCandidateSchedule(...)`, explicitly masks private recruiter notes (`detail.setNotes(null)`) ensuring sensitive feedback, instructions, and internal criteria are never leaked to external candidate portals.

### 4.2 Candidate Communication Service (`RecruitmentCommunicationServiceImpl`)
Located at `com.hyrrapp.modules.recruitment.service.impl.RecruitmentCommunicationServiceImpl`:
- **Template Customization Gating:**
  Evaluates whether the requested communication uses a non-system-default template. If a custom template is requested, enforces `interview.communication.custom_templates`.
- **Automated Reminder Gating:**
  When dispatching candidate reminders (`INTERVIEW_REMINDER`), evaluates entitlement key `interview.communication.automated_reminders`.
- **Event-Driven Integration:**
  `RecruitmentCommunicationEventListener` listens to `InterviewScheduledEvent`, `InterviewRescheduledEvent`, and `InterviewCancelledEvent`, invoking `RecruitmentCommunicationService.handleInterviewEvent(...)` to generate invitations, updates, and cancellations dynamically with merge-tag substitution (`{{candidate_name}}`, `{{job_title}}`, `{{scheduled_start_time}}`, `{{meeting_url}}`).

### 4.3 External Calendar Integration (`InterviewCalendarEventListener`)
Located at `com.hyrrapp.modules.calendar.listener.InterviewCalendarEventListener`:
- Listens for interview scheduling lifecycle events (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`).
- Synchronizes with external calendar systems via `CalendarIntegrationService.createEvent(...)`, `updateEvent(...)`, and `deleteEvent(...)`.
- Employs idempotent webhook processing and event reference tracking in `external_calendar_events`.

---

## 5. Recruiter Frontend Interface (Vanilla JavaScript & ES Modules)

The recruiter scheduling interface was modernized and enhanced in `src/main/resources/static/app/recruiter/interview-scheduling/`:

1. **`interview-scheduling.html`:**
   - Multi-Interviewer Panel Picker: Interactive tag/chip selector to add or remove interviewers dynamically.
   - Timezone Selector: Supports global IANA timezones (UTC, IST, EST, PST, GMT, JST).
   - Live Conflict Check & Slot Suggestion Buttons: Real-time UI controls to audit panel availability before scheduling.
   - Dynamic Communication Template Preview: Preview customized candidate invitation text with variable placeholders.
   - Privacy-Tagged Internal Notes Field: Clear visual indicators indicating notes are restricted to internal hiring team members.
2. **`interview-scheduling.css`:**
   - Clean, modern layout matching HirrApp's enterprise theme.
   - Visual states for conflict detection (Success: green banner, Conflict: yellow warning banner).
   - Responsive multi-interviewer chip container and template preview modal.
3. **`interview-scheduling.api.js`:**
   - Modular REST client encapsulating endpoints:
     - `checkConflicts(companyId, request)`
     - `findAvailableSlots(companyId, request)`
     - `getTemplates(companyId, category)`
     - `previewTemplate(companyId, templateId, payload)`
     - `scheduleInterview(companyId, request)`
     - `rescheduleInterview(companyId, interviewId, request)`
     - `cancelInterview(companyId, interviewId, reason)`
4. **`interview-scheduling.js`:**
   - State-driven controller handling DOM events, candidate and interviewer pre-fetching, live availability evaluation, and error handling for subscription restriction codes (`ENTITLEMENT_DENIED`, `QUOTA_EXCEEDED`).

---

## 6. Automated Test Certification

A comprehensive integration test suite was written and executed using JUnit 5, Mockito, and Spring Boot Test:

### 6.1 Test Suite Breakdown (`InterviewSchedulingAndCommunicationSubscriptionTest`)

| Test Case Name | Target Behavior | Result |
|---|---|---|
| `testScheduleInterview_Success_Plan9` | Successful scheduling with all premium capabilities on Plan 9 | **PASSED** |
| `testScheduleInterview_QuotaExceeded_ThrowsException` | Quota rejection when `monthly_scheduled_limit` is exceeded | **PASSED** |
| `testScheduleInterview_CustomTimezoneDenied_Plan8` | Access denial for non-UTC timezone on Starter Plan 8 | **PASSED** |
| `testScheduleInterview_MultiInterviewerDenied_Plan8` | Access denial for multi-interviewer panels on Starter Plan 8 | **PASSED** |
| `testScheduleInterview_ConflictDetectionDenied_ThrowsException` | Access denial when conflict detection capability is disabled | **PASSED** |
| `testScheduleInterview_DetectsConflict_ThrowsException` | Schedule failure when an assigned interviewer is busy | **PASSED** |
| `testRescheduleInterview_Success_IncrementsRescheduleCount` | Increments `reschedule_count` and updates `last_rescheduled_at` | **PASSED** |
| `testCancelInterview_Success` | Successfully cancels interview, frees slots, and updates status | **PASSED** |
| `testCandidateSchedule_HidesInternalNotes` | Candidate privacy masking: internal notes set to null | **PASSED** |
| `testRecruiterSchedule_RetainsInternalNotes` | Recruiter view retains internal notes for hiring team | **PASSED** |
| `testSendCommunication_CustomTemplatesDenied_Plan8` | Access denial when custom communication templates are used on Plan 8 | **PASSED** |
| `testSendCommunication_AutomatedRemindersDenied_Plan8` | Access denial when automated reminders are dispatched on Plan 8 | **PASSED** |
| `testSendCommunication_CustomTemplatesAllowed_Plan9` | Allows custom branded templates on Enterprise Plan 9 | **PASSED** |
| `testEventListenerDispatchesInvitation` | End-to-end event dispatch from scheduling event to candidate email | **PASSED** |
| `testCalendarSyncOnSchedule` | Verifies calendar event creation via `CalendarIntegrationService` | **PASSED** |
| `testCalendarSyncOnReschedule` | Verifies calendar update dispatch upon rescheduling | **PASSED** |
| `testCalendarSyncOnCancel` | Verifies calendar deletion dispatch upon cancellation | **PASSED** |

### 6.2 Test Execution Results

Command executed:
```bash
.\mvnw.cmd test "-Dtest=InterviewSchedulingAndCommunicationSubscriptionTest,InterviewSchedulingAvailabilityAndConflictDetectionTest,RecruitmentCommunicationManagementTest"
```

**Outcome:**
* **Total Tests Run:** 54
* **Failures:** 0
* **Errors:** 0
* **Skipped:** 0
* **Build Status:** **BUILD SUCCESS**

---

## 7. Security, Tenant Isolation & Privacy Audit

1. **Multi-Tenant Isolation:**
   - All interview queries, conflict checks, and communication dispatches strictly filter by `company_id`.
   - Access across tenant boundaries throws authorization/resource not found exceptions.
2. **Candidate Privacy Protection:**
   - Candidate-facing endpoints (`CandidateInterviewScheduleResponse`) enforce zero-knowledge leakage of recruiter notes, evaluation rubrics, and interviewer scoring criteria.
3. **Idempotency & Concurrency:**
   - Rescheduling operations cancel prior external calendar instances and issue new unique booking identifiers.
   - Outbox pattern and transactional event listeners guarantee that calendar synchronization and candidate notifications only fire if the database transaction commits successfully.
4. **Subscription Entitlement Guardrails:**
   - Evaluated server-side via `EntitlementEvaluationService.hasCapability(...)` before database modifications occur.
   - Quota usage is registered atomically in `billing_usage_records` and `billing_usage_rollups`.

---

## 8. Conclusion

Module 64 has been fully implemented, validated, and integrated into the HirrApp platform. It seamlessly connects enterprise interview scheduling and candidate communication workflows with the centralized subscription engine, preserving database integrity, privacy boundaries, and backwards compatibility.

