# Billing flow

## Purpose and scope

This guide presents the feature flow in plain language and as a visual sequence. It follows the representative source path in [overview](overview.md) and [backend](backend.md). Alternate controllers may expose operations with different rules.

## Flow in plain language

1. The customer selects a plan or starts a payment operation.
2. The billing endpoint validates the request and creates a pending transaction with the configured provider.
3. A verified, deduplicated provider callback updates transaction/subscription state and entitlements.
4. The UI reads persisted billing status; a browser redirect alone does not grant access.

Provider status checks only query Razorpay for provider-formatted IDs. Synthetic or malformed legacy IDs remain unverified and are excluded from amount comparisons until reconciled; mock-created IDs carry an explicit `order_mock_` prefix.

### Source handoffs

1. **Start:** `frontend/app/user/subscription/subscription.js` leads into `CustomerCheckoutController`.
2. **Rules:** `CustomerCheckoutController` delegates business decisions to `PaymentOrchestrationServiceImpl`.
3. **Data:** the service reads or updates `PaymentTransactionRepository`; transaction and ownership rules are enforced by the implementation.
4. **Return:** the endpoint maps the domain outcome to a response. Validation and authorization errors stop before protected changes.
5. **Optional work:** integrations and events run only where configured; asynchronous operations must expose durable status.

### UI entry points

- `frontend/app/user/subscription/subscription.js`
- `frontend/app/user/billing/index.html`
- `frontend/app/user/billing/billing.js`
- `frontend/app/user/billing/billing.css`
- `frontend/app/user/billing/billing.api.js`
- `frontend/app/user/subscription/subscription.css`

### Backend entry points

- `BillingAccountController.java`
- `BillingObservabilityController.java`
- `BillingPermissionCustomerController.java`
- `CanonicalAdminPlanController.java`
- `CanonicalPaymentController.java`
- `CanonicalSubscriptionController.java`
- `CheckoutAdminController.java`
- `CheckoutCustomerController.java`
- `CompanySeatCustomerController.java`
- `CouponCustomerController.java`
- `CreditCustomerController.java`
- `CustomerCheckoutController.java`
- `CustomerQuotaController.java`
- `CustomerUsageController.java`
- `CustomerUsageDashboardController.java`

### Provider and event hooks

- `PaymentOrchestrationServiceImpl.java`
- `DiscrepancyDetectionServiceImpl.java`
- `DunningCustomerController.java`
- `PaymentOrchestrationServiceImpl.java`
- `PaymentOrderRequest.java`
- `PaymentOrderResult.java`

## Visual flow

This diagram follows the same action as the numbered walkthrough. Optional work is conditional on configuration; the error branch returns a safe failure response.

```mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CustomerCheckoutController
    participant Guard as Validation and access policy
    participant Logic as PaymentOrchestrationServiceImpl
    participant Store as PaymentTransactionRepository
    participant DB as Database or read model
    participant Hook as Optional configured integration/event

    Caller->>UI: Start feature action
    UI->>Client: Submit command or query
    Client->>Entry: Send request with identity/correlation context
    Entry->>Guard: Validate input, identity, tenant, permission, and state
    alt Invalid request or denied caller
        Guard-->>Entry: Reject before protected operation
        Entry-->>Client: Safe error response
        Client-->>UI: Show validation/access outcome
    else Request is accepted
        Guard-->>Entry: Allow operation
        Entry->>Logic: Invoke feature rule
        Logic->>Store: Read or persist feature state
        Store->>DB: Execute repository operation
        DB-->>Store: Persisted state or conflict
        Store-->>Logic: Return domain records
        opt Side effect configured for this operation
            Logic->>Hook: Dispatch provider/event with correlation
            Hook-->>Logic: Accepted, failed, or retryable outcome
        end
        Logic-->>Entry: Domain result and durable status
        Entry-->>Client: Response DTO or operation status
        Client-->>UI: Render result and next permitted action
    end
```

## Failure and recovery

- Invalid input, missing identity, authorization failure, or tenant mismatch returns a safe error before protected state changes.
- Concurrent updates and duplicate submissions follow feature-specific version/idempotency rules; re-read state before retrying.
- Optional provider/event failures remain pending or failed when asynchronous and follow the owning integration retry/reconciliation policy.
- Use the request/correlation ID to trace UI, API, persistence, and provider work. Do not log credentials or sensitive payloads.

## Related documentation

- [Feature overview](overview.md)
- [Backend implementation and endpoint inventory](backend.md)
- [UI entry points](ui.md)
- [Contracts, security, and data](contracts-security-data.md)
- [Improvements and delivery plan](improvements.md)
