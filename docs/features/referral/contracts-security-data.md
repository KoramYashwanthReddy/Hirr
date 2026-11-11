# Referral contracts, security, and data

## Controller and route inventory

- **ReferralRewardEscrowController.java** — `@RequestMapping("/api/v1/companies/{companyId}/referral/escrow")`; `@PostMapping("/allocate")`; `@GetMapping("/allocations/{allocationId}")`; `@GetMapping("/allocations/ref/{reference}")`; `@GetMapping("/allocations")`; `@GetMapping("/payables/{payableId}")`; `@GetMapping("/payables/ref/{reference}")`; `@GetMapping("/payables")`
- **ReferralInterviewRewardController.java** — `@RequestMapping("/api/v1/referral/interview-rewards")`; `@GetMapping("/interview/{interviewId}")`; `@GetMapping("/application/{applicationId}")`; `@GetMapping("/referral/{referralSubmissionId}")`; `@GetMapping("/{eligibilityId}")`; `@GetMapping("/{eligibilityId}/explanation")`; `@PostMapping("/{eligibilityId}/re-evaluate")`
- **ReferralInterviewRewardAdminController.java** — `@RequestMapping("/api/v1/admin/referral/interview-rewards")`; `@GetMapping("/pending-review")`; `@PostMapping("/{eligibilityId}/resolve")`
- **CompanyReferralFundingController.java** — `@RequestMapping("/api/v1/companies/{companyId}/referral-funding")`; `@GetMapping("/account")`; `@GetMapping("/balance")`; `@PostMapping("/transactions")`; `@PostMapping("/transactions/{transactionReference}/confirm")`; `@PostMapping("/transactions/{transactionReference}/cancel")`; `@GetMapping("/transactions/{transactionReference}")`; `@GetMapping("/transactions")`
- **ReferralHiringVerificationController.java** — `@RequestMapping("/api/v1/referral/hiring")`; `@PostMapping("/application/{applicationId}/verify")`; `@PostMapping("/application/{applicationId}/confirm-joining")`; `@PostMapping("/joining/{confirmationId}/revoke")`; `@GetMapping("/application/{applicationId}/verification")`; `@GetMapping("/application/{applicationId}/joining")`; `@GetMapping("/application/{applicationId}/rewards")`; `@GetMapping("/submission/{referralSubmissionId}/rewards")`
- **ReferralHiringVerificationAdminController.java** — `@RequestMapping("/api/v1/admin/referral/hiring")`; `@GetMapping("/pending-review")`; `@PostMapping("/reward/{eligibilityId}/resolve")`
- **ReferralTaxComplianceController.java** — `@RequestMapping("/api/v1/companies/{companyId}/referral-tax")`; `@PostMapping("/policies")`; `@PutMapping("/policies/{policyId}")`; `@PostMapping("/policies/{policyId}/submit-review")`; `@PostMapping("/policies/{policyId}/approve")`; `@PostMapping("/policies/{policyId}/publish")`; `@PostMapping("/policies/{policyId}/suspend")`; `@PostMapping("/policies/{policyId}/retire")`
- **RecruitmentEventAdminController.java** — `@RequestMapping("/api/v1/admin/recruitment-events")`; `@GetMapping("/metrics")`; `@GetMapping("/failures")`; `@GetMapping("/failures/{id}")`; `@PostMapping("/failures/{id}/retry")`; `@PostMapping("/dispatch-pending")`
- **CurrencyPrecisionController.java** — `@RequestMapping("/api/v1/referral/currency")`; `@GetMapping("/supported")`; `@GetMapping("/validate")`; `@PostMapping("/normalize")`; `@GetMapping("/config")`
- **PlatformCommissionDistributionController.java** — `@RequestMapping("/api/v1/referral")`; `@PostMapping("/commission-policies")`; `@GetMapping("/commission-policies")`; `@GetMapping("/commission-policies/{policyId}")`; `@PutMapping("/commission-policies/{policyId}")`; `@PostMapping("/commission-policies/{policyId}/activate")`; `@PostMapping("/commission-policies/{policyId}/retire")`; `@GetMapping("/commission-policies/{policyId}/versions")`
- **SuperAdminWorkerCoordinationController.java** — `@RequestMapping({"/api/v1/superadmin/referrals/workers", "/api/superadmin/referrals/workers"})`; `@GetMapping("/metrics")`; `@GetMapping("/leases")`; `@PostMapping("/recover")`; `@PostMapping("/sweeps/maturation")`; `@PostMapping("/sweeps/expiration")`
- **SuperAdminReferralPrivacyController.java** — `@RequestMapping("/api/v1/superadmin/referrals/privacy")`; `@GetMapping("/policies")`; `@PutMapping("/policies/{id}")`; `@PostMapping("/retention/execute")`; `@GetMapping("/requests")`; `@PostMapping("/requests/{id}/execute")`; `@PostMapping("/legal-holds")`; `@PostMapping("/legal-holds/{id}/release")`
- **ReferralPrivacyCandidateController.java** — `@RequestMapping("/api/v1/referrals/privacy")`; `@PostMapping("/requests")`; `@GetMapping("/requests")`; `@GetMapping("/classification-catalog")`
- **ReferralCreditMigrationController.java** — `@RequestMapping("/api/v1/referral-credits-migration")`; `@PostMapping("/runs")`; `@GetMapping("/runs/{runReference}")`; `@GetMapping("/runs")`; `@GetMapping("/exceptions")`; `@PostMapping("/exceptions/{exceptionReference}/resolve")`
- **ReferralCreditAwardWorkflowController.java** — `@RequestMapping("/api/v1/referral-credit-awards")`; `@PostMapping("/evaluate-eligibility")`; `@PostMapping("/issue")`; `@PostMapping("/{creditAwardReference}/approve")`; `@PostMapping("/{creditAwardReference}/reject")`; `@PostMapping("/{creditAwardReference}/re-evaluate")`; `@GetMapping("/{creditAwardReference}")`; `@GetMapping`
- **ReferralCreditAwardIntegrationController.java** — `@RequestMapping("/api/v1/referral-credits-integration")`; `@PostMapping("/awards")`; `@PostMapping("/awards/mature")`; `@PostMapping("/awards/reverse")`; `@PostMapping("/admin/adjustments")`; `@GetMapping("/awards/{creditAwardReference}")`; `@GetMapping("/awards/submission/{referralSubmissionId}")`; `@GetMapping("/awards/company/{companyId}")`
- **HirrCreditWalletController.java** — `@RequestMapping("/api/v1/hirr-credit-wallets")`; `@GetMapping("/me")`; `@GetMapping("/me/rewards")`; `@GetMapping("/users/{userId}")`; `@GetMapping("/companies/{companyId}")`; `@GetMapping("/{walletReference}")`; `@GetMapping("/platform")`; `@GetMapping("/platform/{platformWalletCode}")`
- **HirrCreditSubscriptionRedemptionController.java** — `@RequestMapping("/api/v1/credit-subscription-redemptions")`; `@GetMapping("/plans")`; `@PostMapping("/preview")`; `@PostMapping("/redeem")`; `@GetMapping("/{redemptionReference}")`; `@GetMapping("/history")`; `@PostMapping("/{redemptionReference}/retry")`; `@PostMapping("/{redemptionReference}/cancel")`
- **HirrCreditsDomainController.java** — `@RequestMapping("/api/v1/referral-credits-domain")`; `@GetMapping("/overview")`; `@GetMapping("/redemption-contracts")`; `@PostMapping("/reward-policies")`; `@PostMapping("/reward-policies/{policyId}/activate")`; `@GetMapping("/reward-policies/company/{companyId}")`; `@PostMapping("/pricing-policies")`; `@PostMapping("/pricing-policies/{pricingPolicyId}/activate")`
- **HirrCreditResumeOperationController.java** — `@RequestMapping("/api/v1/credit-resume-operations")`; `@PostMapping("/preview")`; `@PostMapping("/execute")`; `@GetMapping("/{operationReference}")`; `@GetMapping("/history")`; `@PostMapping("/{operationReference}/reconcile")`

## Security requirements

- Document the authenticated roles/authorities for each operation and enforce them on the server.
- Resolve user and tenant ownership from trusted server-side identity; do not trust submitted owner IDs.
- Validate inputs and constrain pagination, file size, URL targets, and bulk operation limits.
- Redact credentials, tokens, and sensitive personal data from logs and audit events.
- Make mutations idempotent when clients, providers, queues, or operators may retry them.

## Data requirements

Identify the owning entity and repository before changing persistence. Add indexes for measured access patterns, preserve tenant predicates, and ship schema changes through the approved migration flow. Define retention and export/deletion behavior for personal data.

## Contract verification

For each route, record method, path, request/response DTO, success/error status, role, tenant scope, and retry behavior. Test public, authorized, unauthorized, cross-tenant, duplicate, and dependency-failure cases. The source-level route list above is an inventory, not a complete API specification.

## Integration and system handoffs

Provider/event adapter candidates found in this package:

  - `HirrCreditLifecycleServiceImpl.java`
  - `HirrCreditReservationServiceImpl.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Referral feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

```mermaid
sequenceDiagram
    actor Caller
    participant API as Feature API
    participant Guard as Authentication and authorization
    participant Logic as Feature service
    participant Store as Feature data store
    Caller->>API: Submit validated feature request
    API->>Guard: Resolve identity, role, tenant, and scope
    Guard-->>API: Allow or reject
    API->>Logic: Execute feature rule
    Logic->>Store: Read or write within transaction
    Store-->>Logic: Persisted state or conflict
    Logic-->>API: Result DTO or domain error
    API-->>Caller: Status and safe response
```