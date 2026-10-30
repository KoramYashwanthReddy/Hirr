# Projection Consumer and Event-Driven Aggregations

## 1. Consumer Overview

`RecruitmentAnalyticsProjectionConsumer` implements `RecruitmentEventConsumer` (Module 30) under the unique consumer namespace:
`hyrrapp-recruitment.analytics-projection`

## 2. Supported Domain Events

The projection consumer listens to transactional outbox events:
1. `APPLICATION_CREATED` & `APPLICATION_SUBMITTED`: Increments `applicationsReceived`.
2. `APPLICATION_STATUS_CHANGED` & `STAGE_CHANGED`:
   - `SCREENING` / `SHORTLISTED` $\to$ increments `screeningsCompleted`.
   - `REJECTED` $\to$ increments `rejectionsIssued`.
   - `WITHDRAWN` $\to$ increments `withdrawalsRecorded`.
   - `HIRED` $\to$ increments `hiresConfirmed`.
3. `APPLICATION_WITHDRAWN`: Increments `withdrawalsRecorded`.
4. `INTERVIEW_CREATED`: Increments `interviewsScheduled`.
5. `INTERVIEW_COMPLETED`: Increments `interviewsCompleted`.
6. `INTERVIEW_CANCELLED`: Increments `interviewsCancelled`.
7. `JOB_OFFER_GENERATED`: Increments `offersGenerated`.
8. `JOB_OFFER_DELIVERED`: Increments `offersDelivered`.
9. `JOB_OFFER_ACCEPTED`: Increments `offersAccepted`.
10. `JOB_OFFER_REJECTED`: Increments `offersRejected` and `rejectionsIssued`.
11. `JOB_OFFER_EXPIRED`: Increments `offersExpired`.
12. `FINAL_HIRING_CONFIRMED`: Increments `hiresConfirmed`.

## 3. Idempotency and Fault Tolerance

- Consumer inbox deduplication guarantees each event is processed exactly once per consumer.
- Upsert semantics (`findByCompanyIdAndMetricDate` $\to$ update or create) prevent record duplication.

