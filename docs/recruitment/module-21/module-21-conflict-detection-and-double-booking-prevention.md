# Module 21 — Conflict Detection & Double-Booking Prevention

## 1. Executive Summary

Double booking in interview scheduling wastes executive and engineering time, creates friction with high-caliber candidates, and damages an enterprise's employer brand.

Module 21 enforces strict, mathematical conflict detection and database-level concurrency protection to guarantee that no interviewer or candidate can be double-booked across concurrent scheduling requests.

---

## 2. Mathematical Half-Open Interval Model

In scheduling systems, treating intervals as closed $[start, end]$ leads to false positives when consecutive meetings touch boundaries (e.g., 10:00–11:00 and 11:00–12:00). Conversely, treating intervals as open $(start, end)$ fails to detect boundary overlaps.

Module 21 strictly employs standard **half-open intervals** $[start, end)$:

$$\text{Overlap}(A, B) \iff start_A < end_B \land start_B < end_A$$

### Formal Boundary Proofs:

1. **Back-to-Back (Adjacent) Intervals**:
   - Meeting A: $[10:00, 11:00)$
   - Meeting B: $[11:00, 12:00)$
   - $start_A < end_B \implies 10:00 < 12:00$ (True)
   - $start_B < end_A \implies 11:00 < 11:00$ (False)
   - Overlap: **False**. Adjacent meetings are permitted.

2. **Partial Overlap**:
   - Meeting A: $[10:00, 11:00)$
   - Meeting B: $[10:30, 11:30)$
   - $start_A < end_B \implies 10:00 < 11:30$ (True)
   - $start_B < end_A \implies 10:30 < 11:00$ (True)
   - Overlap: **True**. Rejected as conflict.

3. **Complete Enclosure**:
   - Meeting A: $[09:00, 12:00)$
   - Meeting B: $[10:00, 11:00)$
   - $start_A < end_B \implies 09:00 < 11:00$ (True)
   - $start_B < end_A \implies 10:00 < 12:00$ (True)
   - Overlap: **True**. Rejected as conflict.

---

## 3. Scope of Conflict Detection

The `InterviewConflictDetectionService` checks every scheduling, rescheduling, or ad-hoc validation request across five dimensions:

1. **Primary Interviewer Overlap**:
   - Queries `Interview` records where `interviewer_id = :interviewerId` and `status IN ('SCHEDULED', 'RESCHEDULED')`.
   - Excludes the current interview ID (`excludeInterviewId`) during rescheduling.
2. **Panel Member Overlap**:
   - Queries `InterviewAssignment` records for all panelists.
   - Any panelist assigned to another active interview with `status != 'DECLINED'` triggers an interviewer conflict.
3. **Interviewer Working Hours**:
   - Validates that the entire interview duration falls within the interviewer's configured `UserWorkingHours` for that day.
4. **Interviewer Unavailability Exceptions**:
   - Checks against all active `UserAvailabilityException` records (vacation, OOO, illness).
5. **Candidate Overlap**:
   - Queries the candidate associated with the `JobApplication`.
   - Checks if the candidate is already scheduled for another interview in any other job application or interview round at the same time.

---

## 4. Double-Booking Prevention & Concurrency Control

In high-concurrency environments, checking for conflicts and saving a schedule in separate transactions creates a race condition window:

```mermaid
sequenceDiagram
    participant Recruiter1 as Recruiter 1
    participant DB as PostgreSQL Database
    participant Recruiter2 as Recruiter 2

    Recruiter1->>DB: Check Availability Slot [10:00, 11:00) (Free)
    Recruiter2->>DB: Check Availability Slot [10:00, 11:00) (Free)
    Recruiter1->>DB: Schedule Interview A [10:00, 11:00) -> SUCCESS
    Recruiter2->>DB: Schedule Interview B [10:00, 11:00) -> DOUBLE BOOKING!
```

To prevent this race condition, Module 21 employs a dual-defense strategy:

1. **Transactional Revalidation**:
   - Conflict detection is performed inside the `@Transactional` boundary of `InterviewSchedulingServiceImpl.scheduleInterview` and `rescheduleInterview`.
   - The validation runs immediately prior to the database entity write.
2. **Optimistic Locking via Entity Versioning**:
   - The `Interview` entity incorporates an optimistic locking version counter:
     ```java
     @Version
     @Column(name = "version")
     private Long version;
     ```
   - Any concurrent modification to the same interview during rescheduling throws `OptimisticLockingFailureException`, preventing lost updates.
3. **PostgreSQL Composite Indexing**:
   - Optimized indexing on `(interviewer_id, scheduled_at, status)` and `(company_id, scheduled_at)` ensures atomic check queries execute with sub-millisecond latency under serializable or read-committed isolation levels.

---

## 5. Privacy-Safe Conflict Reporting

When a conflict is detected:
- **For Internal Recruiters & Admins**: The response indicates the conflict type (e.g., `INTERVIEWER_OVERLAP`, `WORKING_HOURS_VIOLATION`, `CANDIDATE_OVERLAP`) and the conflicting time range, without disclosing external confidential meeting contents.
- **For Candidates**: The response is sanitized to a generic unavailable notification:
  > `"The selected time slot is no longer available. Please choose another time from the calendar."`
- Candidate names, application IDs, and confidential job titles of conflicting interviews are never exposed in API response payloads or error logs.

