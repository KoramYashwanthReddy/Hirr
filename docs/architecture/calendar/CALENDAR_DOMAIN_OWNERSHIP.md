# CALENDAR DOMAIN OWNERSHIP & SERVICE BOUNDARIES

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. Domain Ownership Principle

The Calendar & Availability domain maintains **single-writer authority** over all calendar connections, provider credentials, working-hours schedules, and computed availability slots.

No other domain or service is permitted to directly write or alter calendar connection state or working hours records.

```
+--------------------------------------------------------------------------------+
|                        CALENDAR & AVAILABILITY DOMAIN                          |
|                                                                                |
|  [ CalendarConnection ]   [ UserWorkingHours ]   [ AvailabilitySlot ]          |
|  - Provider (Google/MS)   - Weekly Schedules     - Time Intervals              |
|  - Encrypted Tokens       - Overnight Flags      - Source (Sync/Manual/Hours)  |
|  - Sync Cursors           - Timezone Specs       - Status (Available/Busy)     |
|  - Health & Error Status  - Breaks & Exceptions  - Optimistic Lock (@Version)  |
+--------------------------------------------------------------------------------+
                               |
                       Scalar IDs & APIs
                               |
                               v
+--------------------------------------------------------------------------------+
|                         INTERVIEW & SCHEDULING DOMAIN                          |
|                                                                                |
|  [ Interview ]            [ InterviewRound ]     [ InterviewParticipant ]      |
|  - Lifecycle State        - Candidate Id         - Interviewer Id (userId)     |
|  - Scheduled Start/End    - Job Application Id   - Feedback & Scorecard        |
+--------------------------------------------------------------------------------+
```

---

## 2. Entity & Data Ownership Table

| Entity / Concept | Authoritative Owner | Consumers | Access Mechanism |
|:---|:---|:---|:---|
| `CalendarConnection` | Calendar Domain | Interview Service, User Profile | REST API (`/api/v1/calendar/connections`) |
| `UserWorkingHours` | Calendar Domain | Interview Service, Scheduling Engine | REST API (`/api/v1/availability/working-hours`) |
| `AvailabilitySlot` | Calendar Domain | Interview Service, Candidate Booking | REST API (`/api/v1/availability/slots`) |
| `Interview` | Interview Service | Calendar Domain (read-only for booking) | REST API / Domain Events (`interview.scheduled.v1`) |

---

## 3. Decoupling Rules

1. **No Cross-Domain JPA Relationships:** Entities in the Calendar domain (`CalendarConnection`, `AvailabilitySlot`, `UserWorkingHours`) never use `@ManyToOne`, `@OneToMany`, or `@ManyToMany` to entities in the Interview or Company domains.
2. **Scalar Linkage:** External entities are referenced exclusively via scalar identifiers (`Long userId`, `Long companyId`, `Long interviewId`).
3. **Transactional Isolation:** Calendar operations and interview booking operations run in separate transactional boundaries. Availability re-validation occurs immediately prior to interview confirmation to prevent race conditions.\n