# Module 26 — Module 25 Integration Contract

## 1. Upstream Contract with Module 25

Module 26 consumes capabilities produced by Module 25 (Offer Generation, Compensation Rules & Approval Management):
1. **Pre-Delivery Eligibility Verification**:
   * Method: `JobOfferService.getDeliveryEligibility(Long companyId, Long offerId, String username)`
   * DTO: `OfferDeliveryEligibilityResponse`
   * Pre-conditions checked:
     * `offer.status == OfferStatus.APPROVED`
     * `!offer.isExpired()`
     * `!offer.isSuperseded`
     * `offer.offerLetterDocumentId != null`
     * Compensation exception approved if required
     * Application status is `OFFER`
2. **Offer Supersession**:
   * Method: `JobOfferService.supersedeOffer(Long companyId, Long offerId, JobOfferCreateRequest request, String username)`
   * Used during negotiation when employer agrees to revised compensation terms: marks previous offer `SUPERSEDED`, generates new revision, and updates links.
3. **Document Retrieval**:
   * Method: `JobOfferService.downloadOfferDocument(Long companyId, Long offerId, String username)`
   * Safely streams binary PDF generated in Module 25 / Module 19 to candidate or recruiter.

