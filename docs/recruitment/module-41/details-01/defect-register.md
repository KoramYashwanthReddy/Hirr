# Module 41: Defect Register & Resolution Audit

## 1. Summary of Defects Discovered During Concurrency Testing

During the rigorous concurrency and idempotency verification of Module 41, four concrete defects were identified, analyzed, and corrected.

---

## 2. Defect Breakdown

### DEF-41-01: Competing Hiring Decisions Race Condition
* **Severity:** High
* **Component:** `HiringDecisionEngineImpl.java`
* **Symptom:** Two hiring managers submitting competing decisions (HIRE vs REJECT) concurrently for the same candidate could both pass the non-superseded check and insert two active decisions simultaneously, leaving the application in an inconsistent dual state.
* **Root Cause:** Decision submission read active decisions via standard non-locking query `findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc` before inserting the new decision row.
* **Resolution:** Introduced pessimistic write lock `jobApplicationRepository.findByIdForUpdate(request.getApplicationId())` in `HiringDecisionEngineImpl.submitDecision`. This serializes concurrent decision submissions on the application row.
* **Verification:** Scenario 08 (`test08_concurrentHiringDecisions_pessimisticLockEnforcesSerialExecution`) passes with 100% deterministic assertion.

---

### DEF-41-02: Missing Event ID in Domain Event Publishing Pipeline
* **Severity:** Critical
* **Component:** `DomainEventPublisherImpl.java` & `JobApplicationServiceImpl.java`
* **Symptom:** Submitting a job application threw `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`.
* **Root Cause:** `JobApplicationServiceImpl.publishApplicationOutboxEvent` built a `DomainEvent` without setting `eventId`. `DomainEventPublisherImpl` then attempted to save an `OutboxEvent` with `eventId == null`. Because `outbox_events.event_id` is defined as `nullable = false`, Hibernate threw a `ConstraintViolationException`, silently marking the active transaction as rollback-only.
* **Resolution:**
  1. Updated `JobApplicationServiceImpl.java` to explicitly generate `UUID.randomUUID().toString()` when building `DomainEvent`.
  2. Updated `DomainEventPublisherImpl.java` to defensively generate a UUID if `event.getEventId()` is null or empty before persisting `OutboxEvent`.
* **Verification:** Scenario 01, 02, and 03 pass without transaction rollback failure.

---

### DEF-41-03: ConcurrentHashMap NullPointerException in Email Template Rendering
* **Severity:** High
* **Component:** `EmailTemplateServiceImpl.java`
* **Symptom:** When recruitment events included null metadata values (e.g., `resumeDocumentId = null` or `formVersionId = null`), `EmailTemplateServiceImpl.render` threw `NullPointerException`.
* **Root Cause:** Line 30 initialized template variables with `new ConcurrentHashMap<>(variables != null ? variables : Map.of())`. In Java, `ConcurrentHashMap` prohibits null keys and null values; calling `putAll` with null entries immediately throws NPE.
* **Resolution:** Replaced `new ConcurrentHashMap<>(...)` with null-safe iteration into a standard `HashMap`, omitting null values safely.
* **Verification:** Scenario 03 and all application submission flows pass without NPE.

---

### DEF-41-04: Ambient Transaction Poisoning by Auxiliary Email Communications
* **Severity:** High
* **Component:** `EmailCommunicationServiceImpl.java`
* **Symptom:** Any runtime exception during email dispatch or rendering caused the outer business transaction to be silently marked as rollback-only, aborting valid candidate actions.
* **Root Cause:** `EmailCommunicationServiceImpl.sendEmail` utilized default propagation (`REQUIRED`). When an exception occurred during email queuing, Spring marked the shared transaction as rollback-only despite the caller handling the error gracefully in a try/catch block.
* **Resolution:** Configured `@Transactional(propagation = Propagation.REQUIRES_NEW)` on `EmailCommunicationServiceImpl.sendEmail`. This establishes an independent transaction boundary for email queuing that cannot corrupt or rollback the caller's recruitment transaction.
* **Verification:** Scenario 03 and Scenario 14 pass cleanly with isolated transactions.

