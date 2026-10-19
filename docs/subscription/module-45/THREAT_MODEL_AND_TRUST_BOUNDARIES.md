# Module 45: Threat Model & Trust Boundaries

## Enterprise Threat Model and Attack Surface Specification

### 1. Threat Modeling Methodology
The HirrApp Billing Platform threat model applies the STRIDE methodology (Spoofing, Tampering, Repudiation, Information Disclosure, Denial of Service, Elevation of Privilege) tailored specifically to multi-tenant B2B SaaS billing, distributed transaction coordination, and cryptographic payment verification.

```mermaid
graph TD
    subgraph Untrusted External Zone
        ATK[Adversary / Malicious Tenant]
        PUB[Public API Caller / Anonymous Visitor]
    end

    subgraph Boundary 1: Edge & Ingress
        WAF[Reverse Proxy / WAF]
        FLT[SafeHttpLoggingFilter & RateLimiter]
    end

    subgraph Boundary 2: Application Security & Authorization
        SEC[Spring Security & JWT Filter]
        BOG[BillingOwnershipGuard & RBAC Engine]
    end

    subgraph Boundary 3: Domain & Financial Processing
        CHK[Checkout & Pricing Engine]
        PAY[Cryptographic Payment Verification SEC-01]
        WHK[Durable Webhook Ingestion SEC-02]
        REF[Refund & Reversal Orchestration]
    end

    subgraph Boundary 4: Persistence & Storage
        DB[(PostgreSQL Encrypted Envelopes)]
        CACHE[(Redis Distributed Cache)]
        AUD[(Tamper-Evident SHA-256 Audit Ledger)]
    end

    PUB -->|HTTP/REST| WAF
    ATK -->|Forged Request / Tampered ID| WAF
    WAF --> FLT
    FLT --> SEC
    SEC --> BOG
    BOG --> CHK
    BOG --> PAY
    BOG --> WHK
    BOG --> REF
    CHK --> DB
    PAY --> DB
    WHK --> DB
    REF --> DB
    BOG --> CACHE
    PAY --> AUD
    REF --> AUD
```

---

### 2. Trust Boundaries & Threat Scenarios

| Boundary ID | Source -> Destination | STRIDE Classification | Threat Description | Defending Security Control |
|---|---|---|---|---|
| **TB-01** | Browser -> Backend Public Endpoints | Spoofing & Information Disclosure | Anonymous attacker enumerates draft pricing plans or probes unreleased enterprise tiers via `?activeOnly=false` | Server-side role inspection in `PlanCatalogController` enforcing `activeOnly=true` for non-admins (SEC-45-01) |
| **TB-02** | Authenticated Tenant -> Customer Endpoints | Tampering & Elevation of Privilege (BOLA/IDOR) | Tenant A attempts to access Tenant B's subscription, invoice PDF, payment transactions, or quota | Server-side principal resolution in `BillingOwnershipGuard`, strict membership checks, and non-disclosing 403 responses |
| **TB-03** | Client -> Checkout Order Creation | Tampering | Attacker tampers with price, currency, or plan ID in request body | Server-side authoritative price resolution via `PricingEngineService.resolvePrice` ignoring client price hints |
| **TB-04** | Client / Gateway -> Payment Verification | Spoofing & Tampering | Attacker submits fabricated payment order ID or tampered HMAC signature | Fail-closed cryptographic verification in `PaymentVerificationService` & `SubscriptionActivationGuard` (SEC-01) |
| **TB-05** | Gateway -> Webhook Ingestion Endpoint | Spoofing & Repudiation | Adversary sends forged webhook events or replays prior valid webhook deliveries | Raw byte HMAC-SHA256 signature verification and durable PostgreSQL event deduplication (SEC-02) |
| **TB-06** | Customer -> Refund Endpoint | Tampering & Repudiation | Attacker attempts negative refunds, overdraws refundable balance, or requests refund for another tenant | Server-side balance calculation, decimal validation, and multi-tenant transaction ownership validation |
| **TB-07** | Internal Service -> Log Sinks / Output | Information Disclosure | Unhandled database connection errors or diagnostic traces leak embedded credentials | Pre-serialization regex and Jackson tree sanitization via `SensitiveDataRedactor` (Module 44) |
| **TB-08** | Client -> Coupon Reservation | Tampering & IDOR | Tenant B attempts to release Tenant A's company coupon reservation | Server-side company ownership validation in `CouponServiceImpl.releaseCouponReservation` (SEC-45-02) |
