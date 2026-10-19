# Module 11 — Payment Provider Adapter Contract & Architecture

## 1. Executive Summary

Module 11 establishes a provider-independent payment provider integration and adapter layer for HirrApp. The subscription and checkout domains are completely decoupled from third-party payment gateways, SDK structures, and provider-specific data models.

HirrApp core services interact exclusively with normalized domain interfaces:
- `PaymentProviderAdapter`: Defines stable lifecycle operations.
- `PaymentProviderRegistry`: Resolves adapters dynamically and prevents scattered `switch(provider)` conditionals.
- `RazorpayPaymentProviderAdapter`: Production-ready concrete adapter leveraging RFC 2104 HMAC-SHA256 signature verification and order creation.

---

## 2. Core Provider Abstraction Interfaces

### 2.1. `PaymentProviderAdapter` Contract

```java
package com.hyrrapp.modules.billing.payment;

public interface PaymentProviderAdapter {
    String getProviderIdentifier();
    PaymentProviderCapabilities getCapabilities();
    boolean isConfigured();
    boolean isEnabled();
    PaymentOrderResult createOrder(PaymentOrderRequest request);
    PaymentStatusResult retrievePaymentStatus(String providerPaymentId, String providerOrderId);
    PaymentRefundResult initiateRefund(PaymentRefundRequest request);
    ProviderHealthResult checkHealth();
    boolean verifyPaymentSignature(String orderId, String paymentId, String signature);
}
```

### 2.2. Capability Matrix (`PaymentProviderCapabilities`)

Each adapter explicitly declares its supported features to prevent runtime failures:
- `supportsOrderCreation`: Whether the provider generates pre-checkout orders/sessions (e.g., Razorpay `order_id`).
- `supportsHostedCheckout`: Hosted redirection checkout support.
- `supportsDirectCardCapture`: Direct API token/card charging.
- `supportsRefunds`: Server-side refund initiation capability.
- `supportsSignatureVerification`: Cryptographic signature validation capability.
- `supportedCurrencies`: Set of ISO-4217 currency codes supported (e.g., `INR`, `USD`).
- `supportedPaymentMethods`: Supported methods (e.g., `CARD`, `UPI`, `NETBANKING`, `WALLET`).

---

## 3. Normalized Data Transfer Objects

All provider-specific SDK payloads are converted to and from canonical HirrApp DTOs:

| DTO | Purpose | Key Attributes |
|---|---|---|
| `PaymentOrderRequest` | Provider order creation inputs | `transactionId`, `billingAccountId`, `amount`, `currency`, `receipt`, `notes` |
| `PaymentOrderResult` | Normalized order creation output | `orderId`, `status`, `amount`, `currency`, `keyId`, `providerSpecificPayload` |
| `PaymentStatusResult` | Normalized status fetch output | `providerPaymentId`, `providerOrderId`, `status`, `amount`, `currency`, `failureReason` |
| `PaymentRefundRequest` | Normalized refund request | `paymentId`, `refundAmount`, `currency`, `reason`, `idempotencyKey` |
| `PaymentRefundResult` | Normalized refund result | `refundId`, `paymentId`, `amount`, `status`, `failureReason` |
| `ProviderHealthResult` | Administrative health check | `providerIdentifier`, `healthy`, `message`, `latencyMs`, `checkedAt` |

---

## 4. Provider Registry (`PaymentProviderRegistry`)

- Dynamically collects all beans implementing `PaymentProviderAdapter`.
- Thread-safe adapter registration and resolution via provider identifier (case-insensitive).
- Safe fallback resolution to default provider configured via `app.billing.provider.default` or `billing_platform_settings`.
- Safe configuration projection (`PaymentProviderConfig`) masking private API secrets (`rzp_test_...` -> `rzp_test_****`) for Super Admin interfaces.
- Prevents unauthenticated customers from requesting arbitrary or disabled provider implementations.

---

## 5. Concrete Adapter: `RazorpayPaymentProviderAdapter`

### 5.1. Rationale & Architecture
- Operates in Indian Rupee (`INR`) and international currencies supported by Razorpay.
- Uses native Java `javax.crypto.Mac` with `HmacSHA256` to avoid runtime dependencies on vulnerable or heavy external SDK jars.
- Integrates with `RazorpayHelperService` for authoritative cryptographic signature checks.

### 5.2. Error Normalization
Third-party errors are mapped to `PaymentErrorCategory`:
- `AUTHENTICATION_FAILURE` -> Bad key/secret.
- `INVALID_PAYMENT_REQUEST` -> Malformed amounts, bad currencies.
- `SIGNATURE_VERIFICATION_FAILED` -> Tampered client callbacks.
- `PROVIDER_UNAVAILABLE` / `NETWORK_TIMEOUT` -> Transient connection issues.
- `UNSUPPORTED_OPERATION` -> Operations not supported by provider.
