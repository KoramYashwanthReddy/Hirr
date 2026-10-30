# Module 21 — Interview Scheduling & Availability Architecture

## 1. Architectural Scope & Objectives

Module 21 establishes a centralized, time-zone-aware, concurrency-safe interview scheduling and availability management engine in HirrApp. Building upon the canonical interview planning foundation established in Module 20 (`Interview` and `InterviewAssignment`), Module 21 governs the temporal execution lifecycle of interviews:
1. Validating and committing scheduled interview occurrences.
2. Managing interviewer working hours, recurring availability, and date-specific exceptions.
3. Enforcing rigorous mathematical conflict detection and double-booking prevention.
4. Converting and formatting dates across participant time zones (candidate, interviewer, recruiter) with Daylight Saving Time (DST) safeguards.
5. Providing safe, atomic rescheduling and cancellation workflows that preserve historical audit trails and release freed time slots.

```
       +-------------------------------------------------------------+
       |                  Recruiter / Coordinator                    |
       +------------------------------+------------------------------+
                                      |
                     POST /scheduling/{id}/schedule
                     POST /scheduling/{id}/reschedule
                                      |
                                      v
       +-------------------------------------------------------------+
       |             InterviewSchedulingService                      |
       |  - Atomic persistence boundary                              |
       |  - Optimistic locking check (@Version)                      |
       |  - Preserves original booking on failure                    |
       +-------------------+---------------------+-------------------+
                           |                     |
                           v                     v
   +-------------------------------+   +-------------------------------+
   |   InterviewTimezoneService    |   | InterviewConflictDetection-   |
   |                               |   |            Service            |
   | - IANA validation             |   | - Half-open interval overlap  |
   | - Client Local -> UTC Instant |   | - Multi-interviewer checks    |
   | - UTC Instant -> Local Display|   | - Working hours validation    |
   | - DST gap & overlap handling  |   | - Unavailability exceptions   |
   |                               |   | - Candidate conflict check    |
   +-------------------------------+   +-------------------------------+
                                                 |
                                                 v
                               +-------------------------------+
                               |  PostgreSQL / JPA Repository  |
                               |  - interviews                 |
                               |  - interview_assignments      |
                               |  - interview_status_history   |
                               |  - user_working_hours         |
                               |  - user_availability_excepts  |
                               +-------------------------------+
```

---

## 2. Key Subsystem Components

### 2.1 Scheduling Subsystem
- Orchestrated via `InterviewSchedulingService` and `InterviewSchedulingServiceImpl`.
- Operates on the canonical `Interview` record, setting `scheduled_at`, `duration_minutes`, `timezone`, `location`, `meeting_link`, and `status`.
- Records every status transition in `interview_status_history` with actor email and documented reason.

### 2.2 Timezone & DST Engine (`InterviewTimezoneService`)
- Ensures canonical timestamp persistence by converting client-localized dates to UTC `LocalDateTime` / `Instant`.
- Safeguards against Daylight Saving Time edge cases:
  - **Forward Spring Gaps**: Detects non-existent local times (e.g. 02:30 AM during a 02:00 -> 03:00 jump) and predictably adjusts forward to the first valid instant.
  - **Backward Autumn Overlaps**: Detects ambiguous local times (e.g. 01:30 AM occurring twice) and predictably selects the earlier standard daylight offset.

### 2.3 Conflict Detection Engine (`InterviewConflictDetectionService`)
- Implements the mathematical half-open interval overlap rule: `[startA, endA)` and `[startB, endB)` overlap if and only if `startA < endB AND startB < endA`.
- Evaluates:
  1. All assigned panelists on the interview (`InterviewAssignment`).
  2. The primary assigned interviewer.
  3. Interviewer working hours (`UserWorkingHours`).
  4. Interviewer unavailability exceptions (`UserAvailabilityException`).
  5. The candidate's other scheduled interviews.

---

## 3. Clear Boundaries with Surrounding Modules
- **Module 20 (Interview Planning)**: Defines the structured interview loop templates and assigns panel members. Module 21 executes the temporal booking.
- **Module 22 (External Calendar Integration)**: Module 21 maintains stable scheduling IDs, leaving third-party Google/Microsoft calendar webhook syncing and ICS downloads to Module 22.
- **Module 23 (Interview Evaluation)**: Keeps scheduling and evaluation statuses completely decoupled.
- **Module 24 (Hiring Decisions)**: Does not make hiring approvals or candidate selection decisions.

