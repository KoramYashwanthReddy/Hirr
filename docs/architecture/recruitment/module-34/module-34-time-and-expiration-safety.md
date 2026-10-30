# Module 34 — Time & Expiration Safety

## 1. Timezone & Clock Invariants
All time calculations throughout Module 34 utilize UTC standard timestamps (`LocalDateTime.now()` anchored to system UTC clock).

## 2. Re-Validation of Business State Before Action
A critical distributed systems rule is enforced in all background workers: **Always re-validate the current database state before mutating entities.**

### Case 1: Interview Reminder Dispatch
When `InterviewReminderJobHandler` executes:
- It queries the database for active interviews within the reminder window.
- It re-verifies `interview.getStatus()`.
- If an interview was cancelled, rescheduled, or completed between the time the job was scheduled and the time it ran, the handler safely skips it.

### Case 2: Job Offer Expiration
When `OfferExpirationJobHandler` executes:
- It invokes `OfferDeliveryAndNegotiationService.processExpiredOffers()`.
- The service inspects candidate offers and verifies `offer.getStatus() == EXTENDED`.
- If a candidate accepted or declined the offer moments before the expiration job executed, the offer is NOT transitioned to `EXPIRED`.

