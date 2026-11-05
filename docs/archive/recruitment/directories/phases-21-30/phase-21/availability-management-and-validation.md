# Module 21 — Availability Management & Validation

## 1. Overview and Core Philosophy

In enterprise recruitment workflows, interviewer availability is a multi-dimensional constraint space. A naive availability model that assumes interviewers are free whenever they do not have a meeting scheduled leads to recruiter frustration, missed interviews, and poor candidate experiences.

Module 21 establishes a layered, deterministic availability management and validation engine that evaluates four distinct layers before declaring any time slot available:

1. **Working Hours Baseline**: Weekly recurring working hours defined per interviewer (`UserWorkingHours`), specifying standard working days and local working hours (e.g., Monday through Friday, 09:00 to 17:00).
2. **Explicit Unavailability Exceptions**: Ad-hoc or planned absence records (`UserAvailabilityException`) covering date ranges, vacations, company holidays, out-of-office blocks, and personal time.
3. **Confirmed Interview Commitments**: Active, non-terminal interviews (`Interview`) where the interviewer is assigned either as the primary interviewer or as an accepted/pending panel member (`InterviewAssignment`).
4. **Time-Zone and DST Boundaries**: All availability calculations are anchored in the interviewer's local time zone, converted dynamically into UTC instant intervals to avoid daylight saving time ambiguities.

---

## 2. Layered Availability Architecture

```mermaid
flowchart TD
    Req[Slot Search / Schedule Request] --> ValTZ[1. Validate IANA Time Zone]
    ValTZ --> FetchWH[2. Fetch Working Hours for Day-of-Week]
    FetchWH --> CheckWH{Within Working Hours?}
    CheckWH -- No --> WHConflict[Reject: Outside Working Hours]
    CheckWH -- Yes --> FetchExc[3. Query UserAvailabilityException]
    FetchExc --> CheckExc{Overlaps Exception?}
    CheckExc -- Yes --> ExcConflict[Reject: Interviewer Unavailable/OOO]
    CheckExc -- No --> FetchInt[4. Query Active Scheduled Interviews]
    FetchInt --> CheckInt{Overlaps Existing Interview?}
    CheckInt -- Yes --> IntConflict[Reject: Interview Conflict Detected]
    CheckInt -- No --> FetchCand[5. Check Candidate Schedule Overlaps]
    FetchCand --> CheckCand{Candidate Booked Elsewhere?}
    CheckCand -- Yes --> CandConflict[Reject: Candidate Schedule Conflict]
    CheckCand -- No --> SlotOK[Slot Valid & Available]
```

---

## 3. Availability Components & Data Modeling

### 3.1 Working Hours (`UserWorkingHours`)
- **Table**: `user_working_hours`
- **Fields**: `user_id`, `day_of_week` (`MONDAY`, `TUESDAY`, etc.), `start_time` (`TIME`), `end_time` (`TIME`), `timezone` (`VARCHAR(50)`), `is_working_day` (`BOOLEAN`).
- **Validation Rule**: A proposed interview interval `[proposedStartUtc, proposedEndUtc)` is converted to the interviewer's local time zone. The interview must fall strictly within `[start_time, end_time]` for that specific day of the week, and `is_working_day` must be `true`. If no working hours are configured, standard enterprise working hours (09:00 to 17:00 local) are applied as a safe default.

### 3.2 Availability Exceptions (`UserAvailabilityException`)
- **Table**: `user_availability_exceptions`
- **Fields**: `user_id`, `start_date` (`DATE` or `TIMESTAMP`), `end_date` (`DATE` or `TIMESTAMP`), `exception_type` (`VACATION`, `SICK`, `PUBLIC_HOLIDAY`, `OUT_OF_OFFICE`), `is_available` (`BOOLEAN`, typically false).
- **Validation Rule**: If `proposedStartUtc < exceptionEndUtc` and `proposedEndUtc > exceptionStartUtc`, the interviewer is considered unavailable and the slot is rejected.

### 3.3 Active Interview Commitments
- Checked across both `interview.interviewer_id` and `interview_assignments.interviewer_id` with statuses in `['SCHEDULED', 'RESCHEDULED']` and assignment statuses not in `['DECLINED']`.

---

## 4. Slot Generation Engine (`findAvailableSlots`)

When a recruiter or hiring manager seeks available interview slots for an interview round:

1. **Parameters**: Target interviewer IDs, start date, end date, duration in minutes (e.g., 45 mins), step size (e.g., 30 mins), and target time zone.
2. **Interval Stepping**: The engine steps through candidate start times within working hours from `startDate` to `endDate`.
3. **Collective Availability Intersection**: For panel interviews involving multiple interviewers:
   $$\text{AvailableSlots} = \bigcap_{i \in \text{Interviewers}} \text{AvailableSlots}(i)$$
   A slot is only presented if **all** required panel members are concurrently available.
4. **Output**: List of available time windows formatted in both UTC and the requested display time zone.

---

## 5. Privacy-Safe Availability Disclosure

In accordance with enterprise data protection standards:
- Candidates viewing available slots or receiving interview invites only see open time windows.
- Interviewers' private calendar contents, meeting subjects, out-of-office reasons (e.g., medical leave), and conflicting candidate names are **strictly withheld**.
- Error messages returned to candidates or non-admin recruiters state: `"The requested time slot is unavailable. Please select another time."` without exposing confidential corporate calendars.

