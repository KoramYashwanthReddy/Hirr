# HirrApp Module 46: Unified Subscription Checkout & Plan Selection UI
## Checkout Architecture & State Machine Specification

### 1. Executive Summary
Module 46 delivers a cohesive, accessible, and enterprise-grade subscription plan selection and checkout experience for HirrApp. Built upon the comprehensive foundational billing services (Modules 04 through 45), Module 46 unifies:
- Published plan catalog comparison with audience filtering (`INDIVIDUAL_USER` vs `COMPANY`) and billing interval toggles (`MONTHLY` vs `ANNUAL`).
- Server-authoritative checkout preview calculation with dynamic seat adjustments, non-burning coupon code validation, and jurisdiction-aware tax quotes.
- Cryptographic payment provider orchestration (Razorpay/Stripe) adhering to fail-closed verification invariants.
- Multi-state checkout modal (`REVIEW` -> `PROCESSING` -> `CONFIRMATION`) with bounded asynchronous polling for pending webhooks.
- Proactive interrupted checkout recovery to prevent duplicate charges when users refresh, drop off, or experience browser navigation interruptions.

---

### 2. End-to-End System Architecture

```mermaid
flowchart TD
    subgraph Frontend [Customer Frontend - upgrade.js / upgrade.html]
        Catalog[Plan Catalog View]
        AudienceToggle[Audience Switcher: Individual vs Teams]
        IntervalToggle[Interval Switcher: Monthly vs Annual]
        ModalReview[Stage 1: Checkout Review Modal]
        ModalProcessing[Stage 2: Payment Processing & Polling]
        ModalConfirm[Stage 3: Verified Confirmation Receipt]
        RecoveryBanner[Interrupted Checkout Recovery Banner]
    end

    subgraph BackendGateway [Billing API Gateway]
        CatalogAPI["GET /api/v1/billing/plans/available"]
        AccountsAPI["GET /api/v1/billing/account/options"]
        PreviewAPI["POST /api/v1/billing/checkouts/preview"]
        CreateAPI["POST /api/v1/billing/checkouts"]
        StatusAPI["GET /api/v1/billing/checkouts/{ref}"]
        VerifyAPI["POST /api/v1/billing/checkouts/verify"]
        ConfirmAPI["GET /api/v1/billing/checkouts/{ref}/confirmation"]
    end

    subgraph CoreServices [Authoritative Domain Services]
        CatalogService[SubscriptionPlanCatalogService]
        PricingService[PricingResolutionService]
        AccountGuard[BillingOwnershipGuard & PermissionValidator]
        CouponEngine[CouponDiscountEngine - Preview Mode]
        TaxEngine[TaxCalculationEngine]
        IdempotencyService[DistributedIdempotencyService]
        CheckoutOrchestrator[CheckoutOrchestrationService]
        PaymentVerifier[PaymentVerificationService / SubscriptionActivationGuard]
        EntitlementProvisioner[SubscriptionActivationService & EntitlementEngine]
        InvoiceRepo[InvoiceRepository]
    end

    subgraph ExternalProvider [Payment Gateway]
        Gateway[Razorpay / Stripe Gateway]
    end

    Catalog --> CatalogAPI --> CatalogService
    AudienceToggle --> CatalogAPI
    IntervalToggle --> CatalogAPI
    ModalReview --> AccountsAPI --> AccountGuard
    ModalReview --> PreviewAPI --> PricingService & CouponEngine & TaxEngine
    ModalReview -- "Confirm & Pay" --> CreateAPI --> CheckoutOrchestrator --> Gateway
    CreateAPI --> IdempotencyService
    ModalProcessing -- "Open Modal / Checkout" --> Gateway
    Gateway -- "Redirect / Handler Callback" --> ModalProcessing
    ModalProcessing -- "Verify Signature" --> VerifyAPI --> PaymentVerifier --> EntitlementProvisioner
    ModalProcessing -- "Pending Polling" --> StatusAPI --> CheckoutOrchestrator
    StatusAPI -- "Completed" --> ConfirmAPI --> InvoiceRepo --> ModalConfirm
    RecoveryBanner -- "Resume" --> ModalProcessing
```

---

### 3. Frontend Component & Information Architecture

#### 3.1 Page A: Subscription Plan Selection & Catalog
- **Audience Selector**: Segregates Candidate/Jobseeker tiers (`CANDIDATE_FREE`, `CANDIDATE_PRO_MONTHLY`, `CANDIDATE_UNLIMITED_ANNUAL`) from Employer/Recruiter tiers (`RECRUITER_BASIC`, `RECRUITER_GROWTH`, `ENTERPRISE_PRO`).
- **Interval Toggle**: Dynamically toggles between `MONTHLY` and `ANNUAL` billing. Highlights the 20% savings badge on annual options.
- **Plan Cards**: Authoritatively rendered from `/api/v1/billing/plans/available`, displaying:
  - Plan name and description.
  - Price with explicit currency and interval description.
  - Recommended badge for popular tiers (`RECRUITER_GROWTH`, `CANDIDATE_PRO_MONTHLY`).
  - Feature entitlement checklist with checkmark icons.
  - Action button (`Select Plan` or `Current Plan`).

#### 3.2 Page B: Checkout Review (Modal Stage 1)
- **Account Selector**: Displays dropdown populated from `/api/v1/billing/account/options`, isolating personal accounts from authorized company accounts.
- **Seat Adjustment Stepper**: Visible only when selected plan target is `COMPANY`. Enforces minimum seats (1) up to plan quota limits, recalculating pricing in real-time.
- **Real-Time Authoritative Preview**: Dispatches debounced POST to `/api/v1/billing/checkouts/preview` on every parameter change. Renders:
  - Base price and interval.
  - Seat multiplier subtotal.
  - Promotional discount breakdown (if coupon applied).
  - Jurisdiction-based tax line items.
  - Final authoritative payable amount.
- **Non-Burning Coupon Input**: Allows customers to test coupons without prematurely consuming usage quotas.
- **Consent Checkbox**: Explicit terms acknowledgment before enabling payment action.

#### 3.3 Page C: Payment Processing (Modal Stage 2)
- **States Handled**:
  1. `CHECKOUT_CREATING`: Button lock and spinner.
  2. `AWAITING_PROVIDER`: Invokes Razorpay checkout handler with server-generated order ID and key.
  3. `VERIFYING_PAYMENT`: Submits payment ID, order ID, and signature to `/api/v1/billing/checkouts/verify`.
  4. `PAYMENT_PENDING`: Bounded polling (up to 30 seconds at 3-second intervals) checking `/api/v1/billing/checkouts/{checkoutReference}`.
  5. `PAYMENT_UNKNOWN`: Displays guidance instructing customer not to re-pay; offers status re-check and customer support references.
  6. `PAYMENT_FAILED`: Explains provider decline reason and permits safe re-attempt with fresh idempotency key.

#### 3.4 Page D: Subscription Confirmation (Modal Stage 3)
- Authoritatively populated from `/api/v1/billing/checkouts/{checkoutReference}/confirmation`.
- Displays:
  - Confirmation status badge (`ACTIVE`).
  - Plan name, interval, and subscription identifier.
  - Payment transaction reference and timestamp.
  - Next billing/renewal date.
  - Direct PDF/HTML invoice download link if generated, or pending snapshot notice.
  - Action links: "View Invoices", "Manage Subscription", "Back to Dashboard".

#### 3.5 Page E: Checkout Recovery Banner
- Detects ongoing checkout references in `sessionStorage` or local storage on initial page load.
- Queries `/api/v1/billing/checkouts/{ref}` to inspect server status:
  - If `PENDING`: Renders non-intrusive recovery banner allowing one-click resumption into Stage 2.
  - If `COMPLETED`: Automatically displays Stage 3 Confirmation.
  - If `FAILED` / `EXPIRED`: Clears session storage to prevent stale states.

---

### 4. Client State Machine

```
      +-------------+
      |   INITIAL   |
      +------+------+
             | (Select Plan)
             v
      +-------------+
      | PLAN_CHOSEN | <-------------------------+
      +------+------+                           |
             | (Open Modal / Fetch Accounts)    | (Back to Selection)
             v                                  |
      +-------------+                           |
      |   REVIEW    +---------------------------+
      +------+------+
             | (Apply Coupon / Change Seats)
             +---> [PREVIEW_LOADING] ---> [PREVIEW_READY] (Updates DOM)
             |
             | (Submit: Create Checkout)
             v
      +-------------------+
      | CHECKOUT_CREATING |
      +------+------------+
             | (API Returns Session & Provider Order)
             v
      +-------------------+
      | AWAITING_PROVIDER |
      +------+------------+
             | (Provider Callback / Handler Done)
             v
      +--------------------+
      | VERIFYING_PAYMENT  +---------------+
      +------+-------------+               | (Signature Failed)
             |                             v
             | (Signature Passed)   +----------------+
             |                      | PAYMENT_FAILED |
             v                      +----------------+
      +-----------------------+
      | SUBSCRIPTION_ACTIVATED|
      +------+----------------+
             | (Fetch Confirmation)
             v
      +--------------------+
      |    CONFIRMATION    |
      +--------------------+
```

---

### 5. Security & Isolation Invariants

1. **Server-Authoritative Payable Sums**: Client JavaScript NEVER computes or transmits payable totals to the session creation API. All financial values are resolved server-side from active versioned plan catalogs.
2. **Strict IDOR & Multi-Tenant Isolation**:
   - `BillingOwnershipGuard.assertCanAccessBillingAccount(auth, accountId)` validates that the calling principal owns or is an authorized administrator of the target organization.
   - Any cross-tenant attempt immediately yields `403 FORBIDDEN` before pricing or sessions are initiated.
3. **Cryptographic Signature Verification**:
   - Webhook and callback payment verification is handled by `PaymentVerificationService` using SHA-256 HMAC fail-closed algorithms.
   - Spoofed callback parameters (`payment_id`, `signature`) fail verification immediately and transition the session to `FAILED`.
4. **Idempotent Session Generation**:
   - Each checkout attempt is bound to a unique `idempotencyKey`. Concurrent submissions reuse or safely return the existing session rather than generating redundant gateway charges.
