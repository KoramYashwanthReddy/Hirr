# MODULE 46: BILLING, PAYMENTS, SUBSCRIPTIONS & ENTITLEMENT ARCHITECTURE

**System:** HirrApp Billing Platform  
**Architecture Classification:** Modular Enterprise Billing Engine  
**Runtime:** Java 21 / Spring Boot 3 / PostgreSQL / Redis / Spring Security  

---

## 1. System Architecture & Context

The HirrApp Billing Platform (Module 46) is the authoritative, centralized subsystem responsible for:
- Versioned subscription plan definition and pricing rules.
- Subscription lifecycle, upgrade/downgrade schedules, and renewals.
- Secure gateway-agnostic checkout orchestration (Razorpay/Stripe).
- Cryptographically validated, durable webhook ingestion and processing.
- Multi-tier entitlement evaluation and dual-quota posting limit enforcement.
- Immutable invoice and line-item financial ledger generation.
- Automated payment and refund reconciliation.

```mermaid
flowchart TD
    Client[Web UI / Mobile Client] -->|Bearer JWT| SecGateway[Spring Security & BillingOwnershipGuard]
    
    subgraph BillingEngine [Module 46: Billing & Entitlements Engine]
        SecGateway --> CheckoutCtl[CustomerCheckoutController]
        SecGateway --> SubCtl[CanonicalSubscriptionController]
        SecGateway --> InvCtl[InvoiceCustomerController]
        SecGateway --> UsageCtl[WorkspaceUsageController]
        
        CheckoutCtl --> PayOrch[PaymentOrchestrationService]
        SubCtl --> SubLifecycle[SubscriptionLifecycleManager]
        SubCtl --> PlanChange[SubscriptionPlanChangeService]
        
        PayOrch --> RazorpayAdapter[RazorpayHelperService]
        PayOrch --> TransRepo[(PaymentTransactionEntity)]
        
        Webhooks[Gateway Webhooks] --> WebhookCtl[PaymentWebhookController]
        WebhookCtl --> WebhookIngest[WebhookIngestionServiceImpl]
        WebhookIngest --> WebhookEvents[(BillingWebhookEventEntity)]
        WebhookIngest --> WebhookProcess[WebhookEventProcessingServiceImpl]
        WebhookProcess --> SubGuard[SubscriptionActivationGuard]
        SubGuard --> SubRepo[(SubscriptionEntity)]
        
        UsageCtl --> WorkspaceUsage[WorkspaceUsageServiceImpl]
        WorkspaceUsage --> EntitleSvc[EntitlementService]
        WorkspaceUsage --> MatrixSvc[FeatureEntitlementMatrixService]
        WorkspaceUsage --> EvalSvc[EntitlementEvaluationService]
    end

    subgraph CoreRecruitment [Recruitment Domain - Module 42 & 43]
        Recruiter[Company Recruiter / Owner] --> JobCtl[CompanyJobController]
        JobCtl --> JobSvc[CompanyJobServiceImpl]
        JobSvc -->|Dual Quota Check & Mutex| EntitleSvc
        JobSvc --> JobRepo[(JobPosting Entity)]
    end
```

---

## 2. Tenancy & Workspace Ownership Model

### 2.1 The Supreme Tenant Anchor
In HirrApp, multi-tenancy adheres strictly to **Zero Ambient Tenancy**:
1. All organization billing operations are anchored to `companyId`.
2. All individual billing operations are anchored to `userId`.
3. Tenancy is **never** inferred from unauthenticated query parameters or client request bodies without server-side validation against `BillingOwnershipGuard`.
4. A caller must possess an active, non-suspended `CompanyMember` record with authorized roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, or privileged recruiter) to view or modify workspace subscriptions.
5. Cross-tenant access attempts immediately trigger `AccessDeniedException` and an audit security record in `BillingSecurityAuthorizationAuditEntity`.

---

## 3. Dual-Quota Enforcement Architecture

HirrApp distinguishes between **Total Cumulative Posting Allowance** and **Concurrent Active Jobs**:

```mermaid
flowchart LR
    JobReq[Job Creation / Publishing Request] --> Lock[Per-Company Mutex Barrier]
    Lock --> Check1{Cumulative Jobs < Total Allowance?}
    Check1 -- No --> DenyTotal[Throw UsageLimitExceededException TOTAL_JOB_POSTING_ALLOWANCE]
    Check1 -- Yes --> Check2{Is Status == ACTIVE?}
    Check2 -- No (Draft) --> SaveJob[Save JobPosting Draft]
    Check2 -- Yes --> Check3{Concurrent Active < Active Limit?}
    Check3 -- No --> DenyActive[Throw UsageLimitExceededException ACTIVE_JOB_POSTINGS]
    Check3 -- Yes --> SaveJob
```

### 3.1 Concurrency Hardening
- Concurrent requests from the same workspace are synchronized using `companyJobLocks.computeIfAbsent(companyId, k -> new Object())`.
- Direct database-level queries (`countByCompanyIdAndStatusIgnoreCase(companyId, 'ACTIVE')` and `countByCompanyId(companyId)`) ensure authoritative counting without caching race conditions.

---

## 4. Payment Gateway Abstraction & Fail-Closed Security

1. **Server-Side Authoritative Pricing:** Clients never submit amounts or currency. The backend calculates subtotal, discounts, and applicable GST (18%) from the canonical database plan record.
2. **Fail-Closed Verification:** If the gateway webhook secret or API key is unconfigured or blank, webhook processing and payment verification fail closed with HTTP 400 Bad Request.
3. **Payload Sanitization:** Gateway raw payloads are restricted to a maximum size of 256 KB. Malformed or oversized payloads are rejected before processing.
4. **Durable Webhook Ingestion:** All incoming webhook events are persisted to `billing_webhook_events` with unique `provider_event_id` constraints before acknowledging HTTP 200 OK to the provider, preventing event loss and duplicate execution.
