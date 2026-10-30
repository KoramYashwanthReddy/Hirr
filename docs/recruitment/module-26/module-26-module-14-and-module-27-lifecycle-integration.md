# Module 26 — Module 14 & Module 27 Lifecycle Integration

## 1. Module 14 Canonical Lifecycle Integration

Module 14 (`ApplicationLifecycleEngine`) enforces authoritative state transitions across the recruitment pipeline. Module 26 directly executes lifecycle transitions upon candidate offer decisions:

### 1.1 Offer Acceptance -> Application `HIRED`
* **Trigger**: Candidate formally accepts an extended offer (`POST /api/v1/candidate/offers/{id}/accept`).
* **Preconditions**:
  * Offer is in `EXTENDED` or `NEGOTIATION_IN_PROGRESS` status.
  * Offer deadline has not passed (`!offer.isExpired()`).
  * Candidate identity matches `offer.candidateId`.
* **Execution Command**:
  ```java
  lifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
          .applicationId(savedOffer.getApplicationId())
          .targetStatus(ApplicationStatus.HIRED)
          .actorEmail(candidateEmail)
          .actorRole("CANDIDATE")
          .candidateInitiated(true)
          .reason("Candidate accepted formal employment offer #" + savedOffer.getId())
          .notes("Accepted at " + savedOffer.getAcceptedAt())
          .build());
  ```
* **Guarantees**:
  * Atomically validates that `OFFER -> HIRED` is an allowed transition in `ApplicationLifecycleEngine.ALLOWED_TRANSITIONS`.
  * Preserves terminal state immutability (once `HIRED`, application cannot be transitioned backwards without explicit super-admin override).

### 1.2 Offer Rejection / Decline -> Application `REJECTED`
* **Trigger**: Candidate formally declines an extended offer (`POST /api/v1/candidate/offers/{id}/decline`).
* **Execution Command**:
  ```java
  lifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
          .applicationId(savedOffer.getApplicationId())
          .targetStatus(ApplicationStatus.REJECTED)
          .actorEmail(candidateEmail)
          .actorRole("CANDIDATE")
          .candidateInitiated(true)
          .reason("Candidate declined employment offer: " + request.getDeclineReason())
          .notes("Offer #" + savedOffer.getId() + " declined at " + savedOffer.getDecisionDate())
          .build());
  ```
* **Guarantees**:
  * Marks application as terminal `REJECTED` with clear audit trail distinguishing candidate-initiated decline from recruiter rejection.

---

## 2. Module 27 Recruitment Task & Notification Integration

* Submitting counterproposals or accepting offers raises domain notifications via `NotificationService`:
  * `NotificationType.OFFER_DELIVERED`
  * `NotificationType.OFFER_ACCEPTED`
  * `NotificationType.OFFER_DECLINED`
  * `NotificationType.OFFER_NEGOTIATION_SUBMITTED`
  * `NotificationType.OFFER_EXPIRED`
  * `NotificationType.OFFER_WITHDRAWN`
  * `NotificationType.OFFER_DEADLINE_EXTENDED`
* Each notification is paired with stable idempotency keys and links to `RelatedResourceType.APPLICATION` with `applicationId`.

