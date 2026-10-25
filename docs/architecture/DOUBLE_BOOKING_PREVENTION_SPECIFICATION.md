# DOUBLE-BOOKING PREVENTION & CONCURRENCY CONTROL SPECIFICATION

**Module:** 33 — Calendar Integration, Availability & Interview Scheduling  
**Author:** HirrApp Enterprise Architecture Team  
**Status:** Active Architectural Standard  

---

## 1. The Scheduling Conflict Problem

In an enterprise recruitment platform, concurrent candidate scheduling requests, multi-interviewer interview panels, and overlapping recruiter actions create high risk for double-booking. A naive "check then insert" approach without concurrency controls fails under race conditions.

---

## 2. Mathematical Definition of Interval Overlap

HirrApp strictly adheres to **half-open interval semantics** $[start, end)$:
- The time window begins at $start$ (inclusive) and ends at $end$ (exclusive).
- Two intervals $A = [start_A, end_A)$ and $B = [start_B, end_B)$ overlap **if and only if**:

$$\text{Overlap}(A, B) \iff (start_A < end_B) \land (end_A > start_B)$$

### Adjacent Intervals Are Not Conflicts
Under half-open interval math, an interview ending at 11:00 AM $[10:00, 11:00)$ and a subsequent interview starting at 11:00 AM $[11:00, 12:00)$ do **not** overlap:
$$(10:00 < 12:00) \land (11:00 > 11:00) \equiv \text{True} \land \text{False} \equiv \mathbf{False}$$

---

## 3. Buffer Window Expansion

When `bufferBeforeMinutes` ($B_{pre}$) or `bufferAfterMinutes` ($B_{post}$) are specified, the busy interval is mathematically expanded:

$$A_{\text{effective}} = [start_A - B_{pre}, end_A + B_{post})$$

---

## 4. Multi-Layer Concurrency Safeguards

HirrApp implements a 4-layer defense in depth against double-booking:

```
[ Incoming Reservation Request ]
               |
               v
  1. Transactional Pre-Check
     (Evaluates Working Hours, Exceptions, Interviews, Slots)
               |
               v
  2. Multi-Interviewer Intersection
     (Verifies ALL required interviewers are concurrently free)
               |
               v
  3. Optimistic Concurrency Control (@Version)
     (Atomic commit on AvailabilitySlot table)
               |
               v
  4. Idempotency Key De-duplication
     (INTERVIEW-{id} ref prevents duplicate inserts)
```

1. **Transactional Boundary (`@Transactional`):** All conflict checks and slot inserts occur inside a single atomic database transaction.
2. **Optimistic Locking:** `AvailabilitySlot` entities contain a `@Version private Long version;` field. Concurrent conflicting writes trigger an `OptimisticLockException` or `CalendarScheduleConflictException`, returning HTTP 409 Conflict to the client.
3. **Idempotency Keys:** Every reservation stores a deterministic reference key: `INTERVIEW-{interviewId}`. Retried requests detect the existing reservation idempotently.
4. **Deterministic Release:** Rescheduling or cancellation of an interview triggers `releaseInterviewSlot(interviewId)`, deleting the reservation and atomically freeing the interval.
