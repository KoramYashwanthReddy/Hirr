# Module 26 — Requirements Traceability Matrix

## 1. Compliance Matrix

| Requirement ID | Requirement Description | Implementing Class / Method | Verification Test Method | Status |
| :--- | :--- | :--- | :--- | :--- |
| **REQ-26-01** | Pre-delivery eligibility gating via Module 25 contract | `OfferDeliveryAndNegotiationServiceImpl.initiateDelivery` | `initiateDelivery_ineligibleOffer_throwsException` | Verified |
| **REQ-26-02** | Transition offer to `EXTENDED` and record attempt | `OfferDeliveryAndNegotiationServiceImpl.initiateDelivery` | `initiateDelivery_success_transitionsToExtended` | Verified |
| **REQ-26-03** | Idempotency key deduplication on delivery dispatch | `OfferDeliveryAndNegotiationServiceImpl.initiateDelivery` | `initiateDelivery_idempotentDuplicate_returnsExistingAttempt` | Verified |
| **REQ-26-04** | Explicit resend with `isResend` flag and reminder subject | `OfferDeliveryAndNegotiationServiceImpl.resendOffer` | `resendOffer_extendedOffer_succeeds` | Verified |
| **REQ-26-05** | Candidate workspace access isolation | `CandidateOfferController`, `OfferDeliveryAndNegotiationServiceImpl.getCandidateOffer` | `getCandidateOffer_wrongCandidate_throwsUnauthorized` | Verified |
| **REQ-26-06** | Candidate view timestamp and count recording | `OfferDeliveryAndNegotiationServiceImpl.getCandidateOffer` | `getCandidateOffer_firstView_recordsTimestampAndAudit` | Verified |
| **REQ-26-07** | Structured negotiation counterproposal submission | `OfferDeliveryAndNegotiationServiceImpl.submitCounterproposal` | `submitCounterproposal_success_transitionsOfferStatus` | Verified |
| **REQ-26-08** | Counterproposal expiration validation | `OfferDeliveryAndNegotiationServiceImpl.submitCounterproposal` | `submitCounterproposal_expiredOffer_throwsException` | Verified |
| **REQ-26-09** | Employer negotiation review (ACCEPT, REJECT, COUNTER) | `OfferDeliveryAndNegotiationServiceImpl.respondToCounterproposal` | `respondToCounterproposal_accept_updatesTerms`, `respondToCounterproposal_reject_restoresExtended` | Verified |
| **REQ-26-10** | Atomic acceptance with Module 14 transition to `HIRED` | `OfferDeliveryAndNegotiationServiceImpl.acceptOffer` | `acceptOffer_success_transitionsToHired` | Verified |
| **REQ-26-11** | Acceptance expiration and race condition prevention | `OfferDeliveryAndNegotiationServiceImpl.acceptOffer` | `acceptOffer_expired_throwsException` | Verified |
| **REQ-26-12** | Offer decline with Module 14 transition to `REJECTED` | `OfferDeliveryAndNegotiationServiceImpl.declineOffer` | `declineOffer_success_transitionsToRejected` | Verified |
| **REQ-26-13** | Employer offer withdrawal with justification | `OfferDeliveryAndNegotiationServiceImpl.withdrawOffer` | `withdrawOffer_success_setsWithdrawn` | Verified |
| **REQ-26-14** | Offer withdrawal prevention for accepted offers | `OfferDeliveryAndNegotiationServiceImpl.withdrawOffer` | `withdrawOffer_alreadyAccepted_throwsException` | Verified |
| **REQ-26-15** | Recruiter deadline extension and revival of expired offers | `OfferDeliveryAndNegotiationServiceImpl.extendDeadline` | `extendDeadline_expiredOffer_reopensToExtended` | Verified |
| **REQ-26-16** | Background expiration scheduler processing | `OfferExpirationScheduler`, `OfferDeliveryAndNegotiationServiceImpl.processExpiredOffers` | `processExpiredOffers_transitionsToExpired`, `scheduler_triggersProcessCleanly` | Verified |
| **REQ-26-17** | Tenant isolation and RBAC security enforcement | `CompanyAccessPolicyService`, `RecruiterOfferDeliveryController` | Full suite coverage | Verified |
| **REQ-26-18** | Pure Vanilla JS frontend adapters without frameworks | `offer-delivery.api.js`, `candidate-offers.api.js` | Direct inspection and API alignment | Verified |

