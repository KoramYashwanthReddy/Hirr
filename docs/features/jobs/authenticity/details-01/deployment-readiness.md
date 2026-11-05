# MODULE 46: INDEPENDENT-DEPLOYMENT READINESS EVALUATION

**System:** HirrApp Billing & Subscriptions Platform  
**Target Architecture:** Microservice Extraction & Modular Independence  
**Evaluation Date:** 2026-10-25  

---

## 1. Evaluation Matrix

| # | Evaluation Dimension | Status | Evidence & Architectural Analysis |
|---|---|---|---|
| 1 | **Independent Maven Build & Packaging** | **PARTIALLY VERIFIED** | The billing package is organized under `com.hyrrapp.modules.billing` and compiles cleanly via Maven. However, it currently shares the parent POM with the HirrApp monolith. Full extraction into a standalone artifact `hyrrapp-billing-service.jar` requires dedicated POM declaration. |
| 2 | **Independent Runtime & Startup** | **PARTIALLY VERIFIED** | The billing subsystem uses Spring Boot 3 autowiring and starts up within the monolith. While modular, extracting it into an isolated Spring Application context requires establishing dedicated S2S authentication filters. |
| 3 | **Externalized Configuration & Secrets** | **VERIFIED** | Razorpay keys, webhook secrets, currency codes, and tax rates are externalized via environment variables and `application.yml` (`app.billing.razorpay.key-id`, `app.billing.razorpay.key-secret`). |
| 4 | **Clear Data Ownership** | **VERIFIED** | Dedicated database tables (`billing_subscription_plans`, `billing_subscriptions`, `billing_payment_transactions`, `billing_invoices`, `billing_webhook_events`) cleanly isolate billing models from core hiring models. |
| 5 | **No Direct Cross-Service Table Access** | **PARTIALLY VERIFIED** | `WorkspaceUsageServiceImpl` and `CompanyJobServiceImpl` access `JobPostingRepository` and `CompanyRepository` via Spring Data interfaces. In a decoupled microservice deployment, these boundary queries must transition to asynchronous Kafka events or REST S2S contracts. |
| 6 | **Documented, Versioned APIs & Events** | **VERIFIED** | All public APIs follow `/api/v1/billing/**` and `/api/v1/subscriptions/**`. Events (`subscription.activated`, `payment.succeeded`, `job.published`) are defined with versioned event envelope schemas. |
| 7 | **Reliable Event Delivery** | **VERIFIED** | Employs `TransactionalOutboxService` (`outboxServiceProvider`) to guarantee at-least-once event delivery to message brokers upon database commits. |
| 8 | **Gateway Failure Isolation** | **VERIFIED** | Gateway integration handles provider timeouts, circuit breaks, and unconfirmed payments gracefully without corrupting internal state. |
| 9 | **Health & Readiness Probes** | **VERIFIED** | Exposes Spring Boot Actuator `/actuator/health` and `/actuator/health/readiness` probes, including database and Redis connectivity checks. |
| 10 | **Independent Test Coverage** | **VERIFIED** | Comprehensive suite of unit and security tests (`CheckoutOrchestrationEngineTest`, `DurableWebhookIngestionSecurityTest`, `AllRolesPremiumAndProFeatureMatrixTest`) execute independently without relying on live external infrastructure. |
| 11 | **Deployment Configuration** | **PARTIALLY VERIFIED** | Docker and container profiles exist for HirrApp, but a standalone Helm chart/Docker compose target for an extracted billing microservice is pending roadmap Module 57. |
| 12 | **Safe Handling of Restarts & Recovery** | **VERIFIED** | All webhook events are durably staged with status `RECEIVED` before processing; crash restarts trigger `WebhookRetryScheduler` to resume pending events safely. |

---

## 2. Extraction Roadmap & Next Steps

1. **Phase 1 (Completed in Module 46):** Enforce strict domain boundaries, authoritative backend entitlement evaluation, fail-closed gateway integrations, and transactional outbox staging.
2. **Phase 2 (Future S2S Decoupling):** Replace direct repository calls between `CompanyJobServiceImpl` and `EntitlementService` with an internal REST S2S client backed by mutual TLS or internal HMAC service keys.
