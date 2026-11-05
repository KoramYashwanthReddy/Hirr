# Module 21 — Initial Interview Scheduling, Availability & Conflict Detection Audit Report

## 1. Executive Summary & Audit Context
As part of the enterprise modernization of HirrApp's recruitment platform, Module 21 builds upon Module 20 (Interview Planning, Interview Rounds & Interviewer Assignment) to deliver an enterprise-grade interview scheduling, availability management, and conflict detection engine.

This audit evaluates the codebase's existing scheduling components, date/time representations, availability models, conflict detection algorithms, and concurrency safeguards, identifying gaps and establishing the implementation blueprint for Module 21.

---

## 2. Codebase Discovery & Existing Scheduling Capabilities

### 2.1 Existing Interview Subsystem
- **Canonical Model (`com.hyrrapp.modules.interview.entity.Interview`)**:
  - Contains core fields: `application_id`, `company_id`, `round`, `interview_type`, `stage`, `interview_title`, `status`, `scheduled_at` (LocalDateTime), `duration_minutes` (Integer), `location`, `meeting_link`, `notes`, `version` (optimistic locking), `plan_id`, and `plan_round_id`.
  - Statuses (`InterviewStatus`): `SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `NO_SHOW`.
- **Panel Assignments (`InterviewAssignment`)**:
  - Added in Module 20: links `interview_id`, `company_id`, `interviewer_id`, `role`, `status`, `reassignment_reason`.
  - Database unique constraint `uq_interview_assignment (interview_id, interviewer_id)`.
- **Existing `InterviewServiceImpl`**:
  - Basic `rescheduleInterview` and `cancelInterview` implementations existed.
  - Basic `validateNoScheduleConflict` checked candidate application user's other interviews, but did not comprehensively validate all multi-assigned interviewers, working hours, availability exceptions, or time zones.

### 2.2 Existing Calendar Subsystem (`com.hyrrapp.modules.calendar`)
- Contains foundational availability entities:
  - `UserWorkingHours`: Weekly recurring schedules per day of week with start/end times and timezone.
  - `UserAvailabilityException`: Date-specific exceptions (`exception_date`, `start_time`, `end_time`, `is_available`, `is_all_day`, `reason`).
  - `AvailabilitySlot`: Discrete available/busy slots with source and timezone.
  - `CalendarAvailabilityService`: Provides working hours management, exception creation, and baseline conflict checking (`CheckConflictRequest`, `ConflictCheckResultDto`, `ConflictDetailDto`).

---

## 3. Gaps and Architectural Deficiencies Identified

1. **Multi-Interviewer Panel Conflict Gaps**:
   - The pre-existing interview conflict check validated candidate `userId`, but failed to check each assigned panel interviewer from `InterviewAssignment`.
   - Interviews with multi-interviewer panels (lead + technical evaluators + observers) could be scheduled even when a panelist was double-booked.
2. **Time-Zone Awareness & DST Gaps**:
   - `scheduled_at` was stored as a raw local date-time without explicit client timezone tracking or conversions between recruiter, interviewer, and candidate time zones.
   - Ambiguous or non-existent local times during Daylight Saving Time (DST) forward/backward transitions lacked explicit policies.
3. **Double-Booking & Persistence-Point Revalidation**:
   - A client-side or preflight conflict check is insufficient under concurrent booking requests. If two recruiters schedule overlapping interviews for the same panelist simultaneously, both could pass a preflight check.
   - The persistence logic requires atomic revalidation inside the database transaction boundary.
4. **Privacy-Safe Conflict Responses**:
   - When a conflict occurs, error messages must not leak other candidates' names, application IDs, or job titles to unauthorized recruiters or candidates.
5. **Safe Rescheduling Invariants**:
   - A reschedule operation must exclude the interview being rescheduled from its own conflict check, while validating all other existing bookings. If validation fails, the original confirmed booking must be preserved intact.
6. **Cancellation Release**:
   - Cancelling an interview must release its time slot from active conflict queries while preserving audit and history records.

---

## 4. Reusable Canonical Assets
- **Entities**:
  - `Interview` (`interviews` table)
  - `InterviewAssignment` (`interview_assignments` table)
  - `InterviewPlan` & `InterviewPlanRound`
  - `JobApplication`
  - `User`
  - `UserWorkingHours` (`user_working_hours` table)
  - `UserAvailabilityException` (`user_availability_exceptions` table)
- **Services**:
  - `CalendarAvailabilityService`: For base working-hours and exception evaluation.
  - `ApplicationLifecycleEngine`: For lifecycle status validation.

---

## 5. Implementation Strategy for Module 21
1. **Time-Zone Utility (`InterviewTimezoneService`)**:
   - Validates IANA timezone IDs.
   - Converts between localized client times and canonical UTC timestamps.
   - Explicitly resolves DST forward gaps (shifting to first valid instant) and backward overlaps (disambiguating to standard offset).
2. **Comprehensive Conflict Detection Service (`InterviewConflictDetectionService`)**:
   - Implements the strict half-open interval overlap rule: `startA < endB AND startB < endA`.
   - Validates candidate conflict (candidate's other active interviews).
   - Validates all assigned panel interviewers from `InterviewAssignment` against other active interviews (`SCHEDULED`, `RESCHEDULED`).
   - Validates against interviewer working hours and date-specific unavailable exceptions.
   - Emits structured, privacy-safe conflict responses (`InterviewConflictResultDto`).
3. **Recruitment Scheduling Service (`InterviewSchedulingService`)**:
   - Atomic scheduling, rescheduling, and cancellation workflows.
   - Revalidates conflicts inside `@Transactional` persistence boundary.
   - Preserves original schedule if rescheduling fails.
   - Logs history transitions into `InterviewStatusHistory`.
4. **REST API**:
   - Full suite under `/api/recruitment/interviews/scheduling`.
   - Candidate-facing read-only schedule view under `/api/recruitment/interviews/candidate/{interviewId}`.
5. **Frontend API Client Adapter**:
   - Vanilla JS `interview-scheduling.api.js` for recruiter and interviewer workspaces.
6. **Automated Testing Suite**:
   - Unit, integration, concurrency, time-zone, DST, conflict, and regression test suite.

