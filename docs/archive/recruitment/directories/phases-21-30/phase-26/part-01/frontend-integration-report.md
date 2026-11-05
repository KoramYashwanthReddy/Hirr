# Module 26 — Frontend Integration Report

## 1. Frontend Architecture & Constraints

Following the platform guidelines:
* **Zero External Frontend Frameworks**: Implemented in clean, modern, pure Vanilla JavaScript (ECMAScript 2022).
* **Location**:
  * Recruiter Adapter: `src/main/resources/static/app/recruiter/offer-delivery.api.js`
  * Candidate Adapter: `src/main/resources/static/app/user/candidate-offers.api.js`

---

## 2. API Adapter Capabilities

### 2.1 `OfferDeliveryApi` (`offer-delivery.api.js`)
* `deliverOffer(offerId, request, companyId)`: Dispatches approved offer with client idempotency key.
* `resendOffer(offerId, request, companyId)`: Re-sends reminder email.
* `getDeliveryHistory(offerId, companyId)`: Retrieves delivery audit attempt records.
* `getNegotiations(offerId, companyId)`: Fetches counterproposals across rounds.
* `respondToCounterproposal(proposalId, request, companyId)`: Submits employer decision (`ACCEPT`, `REJECT`, `COUNTER`).
* `extendDeadline(offerId, request, companyId)`: Submits new expiration date and justification.
* `withdrawOffer(offerId, request, companyId)`: Rescinds pending offer.

### 2.2 `CandidateOffersApi` (`candidate-offers.api.js`)
* `getMyOffers(page, size)`: Lists candidate's offers.
* `getOfferDetail(offerId)`: Fetches comprehensive offer details and records view event.
* `recordView(offerId)`: Explicitly acknowledges offer inspection.
* `downloadOfferLetter(offerId)`: Streams binary PDF blob and triggers local browser download.
* `submitCounterproposal(offerId, counterRequest)`: Submits structured counter terms.
* `acceptOffer(offerId, responseRequest)`: Accepts offer, completing hiring milestone.
* `declineOffer(offerId, declineReason)`: Declines offer with optional reason.

