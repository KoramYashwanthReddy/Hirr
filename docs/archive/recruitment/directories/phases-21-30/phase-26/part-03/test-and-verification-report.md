# Module 26 — Test and Verification Report

## 1. Test Strategy Overview

The verification suite for Module 26 (`OfferDeliveryNegotiationAndAcceptanceTest`) verifies the full spectrum of recruitment offer delivery, candidate counterproposals, employer response flows, atomic acceptance, decline, withdrawal, deadline extension, and background expiration processing.

---

## 2. Test Execution Matrix

### 2.1 Offer Delivery & Gating
* `initiateDelivery_ineligibleOffer_throwsException`: Verifies that if Module 25 contract `OfferDeliveryEligibilityResponse` returns ineligible reasons (status not approved, no PDF), delivery is blocked with `IllegalStateException`.
* `initiateDelivery_success_transitionsToExtended`: Verifies that a valid approved offer transitions to `EXTENDED`, sets `extendedAt`, generates `OfferDeliveryAttempt` with `DELIVERED`, dispatches `EmailType.OFFER_DELIVERED`, and raises candidate in-app notification.
* `initiateDelivery_idempotentDuplicate_returnsExistingAttempt`: Verifies that repeating a delivery request with an existing `idempotencyKey` returns the stored attempt without re-dispatching emails or mutating state.
* `resendOffer_extendedOffer_succeeds`: Verifies that an explicit resend request dispatches a reminder email with `isResend = true` and records attempt with `isResend = true`.
* `resendOffer_expiredOffer_throwsException`: Verifies that resending on an expired offer is prevented.

### 2.2 Candidate Workspace & View Tracking
* `getCandidateOffer_firstView_recordsTimestampAndAudit`: Verifies that a candidate inspecting an offer for the first time records `candidateViewedAt`, increments `candidateViewCount` to 1, and logs `VIEWED_BY_CANDIDATE` audit action.
* `getCandidateOffer_wrongCandidate_throwsUnauthorized`: Verifies candidate access isolation, blocking candidate B from accessing candidate A's offer.
* `getCandidateOffers_returnsCandidatesOffers`: Verifies candidate offer listing pagination.

### 2.3 Structured Negotiation & Counterproposals
* `submitCounterproposal_success_transitionsOfferStatus`: Verifies candidate counterproposal creation, compensation validation, assignment of sequential round numbers, transition of offer status to `NEGOTIATION_IN_PROGRESS`, and notification to hiring team.
* `submitCounterproposal_expiredOffer_throwsException`: Verifies rejection of counterproposal on expired offer.
* `respondToCounterproposal_accept_updatesTerms`: Verifies employer `ACCEPT` response, updates offer terms to match agreed counter amounts, and restores offer to `EXTENDED`.
* `respondToCounterproposal_reject_restoresExtended`: Verifies employer `REJECT` response, leaves terms unchanged, and restores offer to `EXTENDED`.

### 2.4 Acceptance & Rejection Lifecycle (Module 14 Integration)
* `acceptOffer_success_transitionsToHired`: Verifies candidate offer acceptance transitions offer status to `ACCEPTED`, sets `acceptedAt` and `decisionDate`, logs audit record, and invokes `ApplicationLifecycleEngine.executeTransition` with `targetStatus = HIRED` and `candidateInitiated = true`.
* `acceptOffer_expired_throwsException`: Verifies that attempting to accept an expired offer fails fast without transitioning application status.
* `declineOffer_success_transitionsToRejected`: Verifies candidate decline transitions offer status to `DECLINED`, captures decline reason, and triggers `ApplicationLifecycleEngine.executeTransition` with `targetStatus = REJECTED`.

### 2.5 Rescission, Deadline Extension & Expiration
* `withdrawOffer_success_setsWithdrawn`: Verifies employer withdrawal before acceptance sets status `WITHDRAWN`, logs audit reason, and notifies candidate.
* `withdrawOffer_alreadyAccepted_throwsException`: Verifies that already-accepted offers cannot be withdrawn.
* `extendDeadline_expiredOffer_reopensToExtended`: Verifies recruiter deadline extension reopens `EXPIRED` offer back to `EXTENDED` and updates expiration timestamp.
* `extendDeadline_pastDate_throwsException`: Verifies that past expiration dates are rejected with `IllegalArgumentException`.
* `processExpiredOffers_transitionsToExpired`: Verifies background sweep transitions past-deadline offers to `EXPIRED` with `SYSTEM_SCHEDULER` audit action and notifications.
* `scheduler_triggersProcessCleanly`: Verifies that `OfferExpirationScheduler` runs without error.

