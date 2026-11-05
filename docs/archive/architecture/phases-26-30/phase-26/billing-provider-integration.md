# Module 26 — Billing Provider Integration Architecture

## 1. Provider-Neutral Gateway Pattern
To ensure vendor neutrality and prevent vendor lock-in to any specific payment provider (such as Stripe or Razorpay), all billing operations are decoupled through the `BillingProviderGateway` interface:

```mermaid
classDiagram
    class BillingProviderGateway {
        <<interface>>
        +getProviderName() String
        +createCheckoutSession(ProviderCheckoutRequest) ProviderCheckoutResponse
        +cancelSubscription(String, boolean) ProviderSubscriptionResponse
        +fetchSubscriptionStatus(String) ProviderSubscriptionResponse
    }

    class MockBillingProviderGateway {
        +getProviderName() "MOCK"
        +createCheckoutSession()
        +cancelSubscription()
        +fetchSubscriptionStatus()
    }

    class StripeBillingProviderGateway {
        +getProviderName() "STRIPE"
    }

    class RazorpayBillingProviderGateway {
        +getProviderName() "RAZORPAY"
    }

    BillingProviderGateway <|.. MockBillingProviderGateway : default fallback
    BillingProviderGateway <|.. StripeBillingProviderGateway : conditional
    BillingProviderGateway <|.. RazorpayBillingProviderGateway : conditional
```

## 2. Gateway Implementation Details
- **Mock Gateway (`MockBillingProviderGateway`):**
  - Enabled automatically when `hyrrapp.billing.provider=MOCK` (default if missing).
  - Deterministically generates session IDs (`mock_sess_<random>`), provider subscription IDs (`mock_sub_<random>`), and customer IDs (`mock_cust_<companyId>`).
  - Allows full automated testing and local developer runs without external internet access or real payment accounts.
- **Provider Switching:**
  - Configurable via Spring environment: `HIRR_BILLING_PROVIDER=STRIPE` or `HIRR_BILLING_PROVIDER=RAZORPAY`.
  - Service boundary code in `BillingService` references only `BillingProviderGateway`.

## 3. Webhook Idempotency & Replay Protection
Payment webhooks enforce dual verification:
1. **Idempotency Key Verification:** If a webhook with `idempotencyKey` has already been recorded in `payment_records`, the duplicate request returns the existing record immediately with HTTP 200 without executing side-effects.
2. **Cryptographic HMAC Signature:** Verifies webhook payload authenticity using `InternalHmacSigner.verify(...)`.

