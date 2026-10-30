# Module 26 — Existing Repository and Dependency Audit

## 1. Executive Summary

This document performs an exhaustive architectural and code-level audit of HirrApp prior to implementing **Module 26: Offer Delivery, Negotiation, Acceptance & Expiration Management**. It catalogues all existing entities, repositories, services, controllers, database schemas, security configurations, and external integrations to ensure that Module 26 is seamlessly integrated without breaking any existing contracts or violating platform invariants.

---

## 2. Inventory of Existing Predecessors

### 2.1 Module 14 — Application Lifecycle Engine
* **Path:** `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine`
* **Status Matrix:** Governs canonical transitions:
  * `APPLIED -> SCREENING, SHORTLISTED, REJECTED, WITHDRAWN`
  * `SCREENING -> SHORTLISTED, INTERVIEW, REJECTED, WITHDRAWN`
  * `SHORTLISTED -> INTERVIEW, OFFER, REJECTED, WITHDRAWN`
  * `INTERVIEW -> OFFER, REJECTED, WITHDRAWN`
  * `OFFER -> HIRED, REJECTED, WITHDRAWN`
  * Terminal states: `HIRED`, `REJECTED`, `WITHDRAWN`
* **Integration Touchpoints for Module 26:**
  * When candidate accepts offer: Execute lifecycle transition from `OFFER` to `HIRED` (`candidateInitiated = true`).
  * When candidate declines offer: Execute lifecycle transition from `OFFER` to `REJECTED` (`candidateInitiated = true`).
  * When employer withdraws offer: If no other active offer, transition application state if configured, or maintain state with audit trail.

### 2.2 Module 19 — Recruitment Document & Evidence Management
* **Path:** `com.hyrrapp.modules.recruitment.service.RecruitmentDocumentService`, `ApplicationDocument`
* **Integration Touchpoints for Module 26:**
  * Provides secure candidate access to generated offer letters via `offerLetterDocumentId`.
  * Candidates can download their signed/rendered PDF securely without exposing other candidates' documents.

### 2.3 Module 25 — Offer Generation, Compensation Rules & Approval Management
* **Path:** `com.hyrrapp.modules.recruitment.service.JobOfferService`, `JobOffer`, `CompensationRulesEngine`
* **Existing Contract:**
  * `JobOfferService.getDeliveryEligibility(Long companyId, Long offerId, String username)` returns `OfferDeliveryEligibilityResponse`.
  * Pre-delivery criteria enforced:
    1. Offer must be in `APPROVED` status.
    2. Offer must not be expired (`!offer.isExpired()`).
    3. Offer must not be superseded (`!offer.getIsSuperseded()`).
    4. Offer letter document must be generated (`offer.getOfferLetterDocumentId() != null`).
    5. Compensation exceptions, if required, must be approved.
    6. Application must be in `OFFER` status.
  * `JobOfferService.supersedeOffer(...)` handles formal revisions, creating a new offer version and linking previous version.
* **Integration Touchpoints for Module 26:**
  * Delivery gating: Call `getDeliveryEligibility(...)` before initial dispatch.
  * Negotiation counterproposals: When an employer accepts candidate's counterproposal with new terms, call `supersedeOffer(...)` to initiate an approved revision.

### 2.4 Communications Infrastructure (Email & In-App Notifications)
* **Path:** `com.hyrrapp.modules.email.service.EmailCommunicationService`
* **Method:** `sendEmail(SendEmailRequest)` with idempotency key, recipient email, subject, variables, and correlation info.
* **Path:** `com.hyrrapp.modules.notification.service.NotificationService`
* **Method:** `createNotification(CreateNotificationCommand)` for in-app alert delivery.

---

## 3. Database Schema Audit

| Table Name | Existing State | Module 26 Evolution |
| :--- | :--- | :--- |
| `job_offers` | Created with compensation, status, approval, version | Add `candidate_viewed_at`, `candidate_view_count`, `decline_reason`, `withdrawn_reason`, `withdrawn_at`, `withdrawn_by_user_id`, `accepted_at`, `extension_reason`, `extended_by_user_id` |
| `offer_negotiations` | Exists with basic round and counter base salary | Enrich with `counter_variable_compensation`, `counter_sign_on_bonus`, `counter_proposed_start_date`, `counter_pay_period`, `reviewed_by_user_id`, `reviewed_at`, `superseded_offer_id` |
| `offer_terms` | Exists for structured offer term details | Read-only reference for candidate offer review workspace |
| `job_offer_actions` | Exists for audit logging of lifecycle actions | Add Module 26 action types (`DELIVERED`, `RESENT`, `VIEWED_BY_CANDIDATE`, `COUNTERPROPOSAL_SUBMITTED`, `ACCEPTED`, `DECLINED`, `EXPIRED`, `WITHDRAWN`, `DEADLINE_EXTENDED`) |
| `offer_delivery_attempts` | **NEW** | Store delivery dispatch logs, delivery provider message IDs, idempotency keys, delivery channels, resend flags, and errors |

---

## 4. Multi-Tenancy and Authorization Boundaries

1. **Recruiter / Employer Scope:**
   * All recruiter operations require `companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, permission)`.
   * Enforces that recruiters can only deliver, negotiate, extend, or withdraw offers for their authorized company.
2. **Candidate Scope:**
   * Candidate workspace endpoints `/api/v1/candidate/offers/**` verify candidate ownership:
     * `user.getRole() == Role.USER`
     * `offer.getCandidateId().equals(user.getId())`
   * Attempting to view or interact with another candidate's offer returns HTTP 401/403 Unauthorized.

---

## 5. Concurrency and Race Condition Safeguards

1. **Optimistic Locking:**
   * `JobOffer` has `@Version private Long version = 1L;`.
   * Concurrent attempts to accept, withdraw, or expire an offer will fail fast with `OptimisticLockingFailureException`.
2. **Atomic Status Check:**
   * When accepting an offer, the system validates `offer.getStatus() == OfferStatus.EXTENDED` and `!offer.isExpired()`.
   * If an employer withdraws the offer or background scheduler expires the offer a millisecond earlier, acceptance is rejected with a clear domain error.
3. **Idempotency Safeguard:**
   * Delivery dispatches record unique `idempotencyKey` in `offer_delivery_attempts`.
   * Duplicate requests with identical keys are detected and handled without sending duplicate emails.

---

## 6. Audit Conclusion & Implementation Greenlight

All required predecessor services, lifecycle hooks, document repositories, and security guards are operational and verified. We are cleared to proceed with Module 26 implementation.

