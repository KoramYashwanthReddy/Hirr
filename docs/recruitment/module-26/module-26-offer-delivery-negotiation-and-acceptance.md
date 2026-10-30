# Module 26 — Offer Delivery, Negotiation, Acceptance & Expiration Management

## 1. Architectural Overview

Module 26 closes the critical recruitment milestone that connects internal hiring team approvals (Module 25) with the final candidate outcome. It provides a hardened, auditable, multi-tenant, and asynchronous workflow for:
1. **Offer Delivery**: Validating pre-delivery eligibility, dispatching secure communications via email and in-app alerts, tracking delivery provider message IDs, enforcing idempotency via cryptographic/UUID idempotency keys, and handling explicit resends.
2. **Candidate Offer Review Workspace**: Enabling authenticated candidates to inspect all authorized compensation components, benefits, conditions, and deadlines, and to download the official PDF generated in Module 25 / Module 19.
3. **Structured Offer Negotiation**: Supporting multi-round counterproposals with compensation rule validation, recruiter notifications, and formal employer responses (`ACCEPT`, `REJECT`, `COUNTER`) that integrate with offer supersession.
4. **Atomic Offer Acceptance & Rejection**: Guaranteeing race-condition-free acceptance and rejection semantics that directly drive the canonical recruitment state machine in Module 14 (`ApplicationLifecycleEngine.executeTransition` to `HIRED` or `REJECTED`).
5. **Expiration & Deadline Enforcement**: Continuous UTC-based expiration checks via background scheduled workers (`OfferExpirationScheduler`), supplemented by recruiter-managed deadline extensions with mandatory justifications.
6. **Offer Rescission / Withdrawal**: Employer-initiated cancellation before candidate acceptance with durable audit trails and candidate notification.

---

## 2. Core Architectural Components

```
+----------------------------------------------------------------------------------------------------+
|                                      RECRUITER WORKSPACE                                           |
|  POST /api/v1/recruitment/offers/{id}/deliver                                                      |
|  POST /api/v1/recruitment/offers/{id}/resend                                                       |
|  GET  /api/v1/recruitment/offers/{id}/delivery-history                                             |
|  GET  /api/v1/recruitment/offers/{id}/negotiations                                                 |
|  POST /api/v1/recruitment/offers/negotiations/{id}/respond                                         |
|  POST /api/v1/recruitment/offers/{id}/extend-deadline                                               |
|  POST /api/v1/recruitment/offers/{id}/withdraw                                                     |
+----------------------------------------------------------------------------------------------------+
                                      |
                                      v
+----------------------------------------------------------------------------------------------------+
|                         OfferDeliveryAndNegotiationService / ServiceImpl                           |
|  * Idempotency checking via OfferDeliveryAttempt.idempotencyKey                                    |
|  * Module 25 Gating via JobOfferService.getDeliveryEligibility                                      |
|  * Multi-Tenant Isolation via CompanyAccessPolicyService                                           |
|  * Compensation Validation via CompensationRulesEngine                                             |
|  * Email Dispatch via EmailCommunicationService (EmailType.OFFER_*)                                |
|  * In-App Alerts via NotificationService (NotificationType.OFFER_*)                                 |
|  * Canonical Lifecycle Handoff via ApplicationLifecycleEngine.executeTransition                   |
+----------------------------------------------------------------------------------------------------+
                                      ^
                                      |
+----------------------------------------------------------------------------------------------------+
|                                      CANDIDATE WORKSPACE                                           |
|  GET  /api/v1/candidate/offers                                                                     |
|  GET  /api/v1/candidate/offers/{id}                                                                |
|  POST /api/v1/candidate/offers/{id}/viewed                                                         |
|  GET  /api/v1/candidate/offers/{id}/document                                                        |
|  POST /api/v1/candidate/offers/{id}/counterproposal                                                |
|  POST /api/v1/candidate/offers/{id}/accept                                                         |
|  POST /api/v1/candidate/offers/{id}/decline                                                        |
+----------------------------------------------------------------------------------------------------+
```

---

## 3. Key Invariants & Safeguards

1. **Strict Delivery Gating**:
   * An offer cannot be delivered unless it has been formally `APPROVED`, is unexpired, is not superseded, has a generated PDF document, and has any required compensation exceptions approved.
2. **Idempotent Delivery Dispatches**:
   * Every delivery call requires an `idempotencyKey`. If an attempt with that key already exists, the service returns the existing attempt record without triggering redundant emails or duplicate status transitions.
3. **Atomic Acceptance & Concurrency Protection**:
   * Offers utilize JPA `@Version` optimistic locking.
   * If an offer is expired or withdrawn concurrently, the acceptance attempt fails fast with an explanatory error.
   * On successful acceptance, the application status is atomically transitioned to `HIRED` via Module 14's `ApplicationLifecycleEngine`.
4. **Candidate Privacy & Anti-Enumeration**:
   * Candidate workspace endpoints verify candidate ownership (`application.userId == authenticatedUserId`). Any attempt to inspect another user's offer or document returns HTTP 401/403.

