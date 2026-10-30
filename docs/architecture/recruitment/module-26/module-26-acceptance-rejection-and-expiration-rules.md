# Module 26 — Acceptance, Rejection and Expiration Rules

## 1. Acceptance Invariants

1. **Candidate Verification**:
   * Only the user identified by `offer.candidateId` can accept the offer.
2. **Status & Expiration Gating**:
   * An offer can only be accepted if its status is `EXTENDED` or `NEGOTIATION_IN_PROGRESS`.
   * An offer cannot be accepted if `LocalDateTime.now().isAfter(offer.expirationDate)`.
3. **Atomicity**:
   * Both the `JobOffer` status mutation (to `ACCEPTED`) and the `JobApplication` state transition (to `HIRED` via `ApplicationLifecycleEngine`) are executed within a single database transaction.
   * If any failure occurs, the entire transaction rolls back.

---

## 2. Rejection / Decline Rules

1. **Candidate Action**:
   * A candidate may decline an offer at any time while the offer is active.
   * The candidate can supply an optional `declineReason`.
2. **State Transition**:
   * `JobOffer` status transitions to `DECLINED`.
   * `JobApplication` transitions from `OFFER` to `REJECTED` with `candidateInitiated = true`.

---

## 3. Expiration Engine Rules

1. **Background Job**:
   * `OfferExpirationScheduler` runs on schedule (`0 */15 * * * *`).
   * Queries all non-superseded offers in `EXTENDED` or `NEGOTIATION_IN_PROGRESS` where `expirationDate < now`.
2. **State Transition**:
   * Offer status transitions to `EXPIRED`.
   * An audit record with actor `SYSTEM_SCHEDULER` is appended to `job_offer_actions`.
   * An in-app notification (`NotificationType.OFFER_EXPIRED`) is delivered to the candidate.
3. **Re-Opening Expired Offers**:
   * An expired offer can be revived by a recruiter calling `extendDeadline` with a future `expirationDate` and mandatory justification.
   * Status transitions from `EXPIRED` back to `EXTENDED`.

