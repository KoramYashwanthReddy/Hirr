# Module 27 — Module 25 & Module 26 Offer Integration Report

## 1. Context & Business Rules
A pre-hire verification workflow must not be created on speculative or unextended offers. The workflow represents significant compliance effort and operational cost; therefore, it is strictly gated by offer acceptance.

## 2. Integration Points

### 2.1 Pre-Workflow Initiation Gate (Module 26 Acceptance)
- When `POST /api/v1/recruitment/pre-hire/workflows` is invoked, the service queries:
  ```java
  JobOffer offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)
  ```
- **Validation Rules**:
  1. An offer must exist for the application.
  2. The offer must not be superseded (`isSuperseded == false`).
  3. `offer.getStatus()` must equal `OfferStatus.ACCEPTED`.
  4. If status is `DRAFT`, `PENDING_APPROVAL`, `EXTENDED`, `NEGOTIATION_IN_PROGRESS`, `DECLINED`, `EXPIRED`, or `WITHDRAWN`, the service rejects workflow creation with `IllegalStateException`.

### 2.2 Offer Version Snapshotting
- The workflow captures the offer ID and version at initiation:
  - `PreHireWorkflow.offerId = offer.getId()`
  - `PreHireWorkflow.offerVersion = offer.getVersion()`
- This creates an immutable binding between the verified candidate onboarding process and the accepted employment terms.

### 2.3 Re-Verification at Final Hiring Confirmation
- Before executing the final transition to `HIRED`, the service re-reads the bound `JobOffer` from database to confirm it remains in `OfferStatus.ACCEPTED`.
- If the offer was rescinded or renegotiated in the interim, the final confirmation fails.

