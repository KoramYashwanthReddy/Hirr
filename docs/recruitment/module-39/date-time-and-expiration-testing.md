# Date/Time and Expiration Testing Specification

## 1. Overview

Temporal calculations, deadline enforcement, interview time windows, and offer expiration mechanics form critical business rules within the HirrApp recruitment engine. This document details the time-handling guarantees, boundary scenarios, and automated test verifications.

---

## 2. Core Temporal Rules & Implementations

### 2.1 Standard Time Representation
* **Storage Standard**: All timestamps are stored in UTC (`TIMESTAMP WITH TIME ZONE` in PostgreSQL, `LocalDateTime` / `Instant` in Java 21).
* **System Clock Abstraction**: Domain services utilize `Clock.systemUTC()` to ensure reproducible testing via mocked or shifted clocks.

### 2.2 Job Offer Expiration Lifecycle
* **Expiration Specification**:
  When a job offer is created, an `expirationDate` (`LocalDateTime`) is established based on corporate SLA policy (default: 7 to 14 days, or custom input `expirationDays`).
* **Validation at Candidate Response**:
  Whenever a candidate attempts to accept an offer via `JobOfferLifecycleService.respondToOffer(...)`:
  ```java
  if (offer.getExpirationDate() != null && LocalDateTime.now().isAfter(offer.getExpirationDate())) {
      throw new BusinessValidationException("Cannot accept expired offer: expired at " + offer.getExpirationDate());
  }
  ```
* **Automated Test Evidence**:
  In `RecruitmentLifecycleAndStateTransitionVerificationTest.testOfferCandidateCannotAcceptDraftOrPendingOrExpired()`:
  - An offer with `expirationDate = LocalDateTime.now().minusDays(1)` is loaded.
  - Candidate acceptance attempt is rejected immediately with `BusinessValidationException` containing `"expired offer"`.
  - The offer state remains unaccepted.

### 2.3 Scheduled Expiration Sweeper
* **Background Scheduler**: `JobOfferExpirationScheduler` runs periodically (e.g., cron every hour) searching for:
  ```sql
  SELECT o FROM JobOffer o 
  WHERE o.status = 'DELIVERED' 
    AND o.expirationDate < :now
  ```
* **State Transition**: Transitions eligible offers to `EXPIRED`, updates audit records, and emits `JOB_OFFER_EXPIRED` events to the transactional outbox.

### 2.4 Interview Scheduling Boundaries
* **Past-Date Prohibition**: Interviews cannot be scheduled in the past (`scheduledAt.isBefore(LocalDateTime.now())` throws validation exception).
* **Duration Constraints**: `durationMinutes` must be strictly positive (e.g., 15, 30, 45, 60, 90 mins).
* **Rescheduling Invariant**: Rescheduling updates `scheduledAt` to a valid future timestamp and increments the rescheduling counter. Rescheduling is strictly forbidden if the interview has already occurred (`COMPLETED`) or been `CANCELLED`.

