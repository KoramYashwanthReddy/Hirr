# HirrApp Subscription Platform — API Contract Inventory

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Total Verified Endpoints:** 36 (35 existing + 1 Module 01 Architecture Status)  
**Security Standard:** Spring Security 6+ / JJWT Role Enforcement / Fail-Closed Signatures  

---

## 1. Overview & Protocol Standards

All subscription and billing APIs adhere to RESTful conventions:
* Standard JSON envelope: `com.hyrrapp.common.api.ApiResponse<T>` containing `success`, `message`, `data`, and `timestamp`.
* Error responses return `ApiResponse.error(message)` with appropriate HTTP status codes (400, 401, 403, 404, 500).
* All administrative endpoints require valid JWT authentication with `ADMIN` or `SUPER_ADMIN` roles.
* Payment verification and webhook endpoints enforce cryptographic HMAC-SHA256 signature checks.

---

## 2. Complete Endpoint Inventory

### A. Public Plan Catalog APIs (`PlanCatalogController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/v1/plans` | None | `ApiResponse<List<SubscriptionPlanEntity>>` | Public | None | Audience parameter optional (`COMPANY` or `INDIVIDUAL_USER`) | `SuperAdminBillingService` | **COMPLETE** |
| `GET` | `/api/v1/plans/{code}` | None | `ApiResponse<SubscriptionPlanEntity>` | Public | None | Non-blank path variable | `SuperAdminBillingService` | **COMPLETE** |

---

### B. Payment Webhook Ingestion (`PaymentWebhookController`)

| Method | Endpoint Route | Request Body & Headers | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `POST` | `/api/v1/webhooks/payments/razorpay` | Raw JSON string payload; Header: `X-Razorpay-Signature` | `ApiResponse<Map<String, Object>>` | Public Endpoint | None | **Fail-closed**: Webhook secret required; HMAC signature verification mandatory | `SuperAdminBillingService.processWebhook` | **PARTIAL (FAIL-CLOSED SECURED)** |

---

### C. Architecture & Governance APIs (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/architecture-status` | None | `ApiResponse<SubscriptionArchitectureStatusDto>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Read-only | `SubscriptionArchitectureService` | **COMPLETE (NEW IN M01)** |

---

### D. Operational Overview & Metrics (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/overview` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/active-subscription` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |

---

### E. Subscription Plan Administration (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/plans` | None | `ApiResponse<List<SubscriptionPlanEntity>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |
| `POST` | `/api/super-admin/billing/plans` | `Map<String, Object>` (name, code, price, features) | `ApiResponse<SubscriptionPlanEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Unique plan code; positive price; valid audience | `SuperAdminBillingService` | **COMPLETE (DUPLICATE CODE ENFORCED)** |
| `DELETE` | `/api/super-admin/billing/plans/{id}` | None | `ApiResponse<Void>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid plan ID | `SuperAdminBillingService` | **COMPLETE** |
| `PATCH` | `/api/super-admin/billing/plans/{id}/status` | Query param: `status` | `ApiResponse<SubscriptionPlanEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid `PlanStatus` enum | `SuperAdminBillingService` | **COMPLETE** |

---

### F. Company Subscriptions & Quotas (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/company-subscriptions` | Query param: `status` (optional) | `ApiResponse<List<Map<String, Object>>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |
| `POST` | `/api/super-admin/billing/subscriptions/override-status` | `Map<String, Object>` (`subscriptionId`, `status`) | `ApiResponse<SubscriptionEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid `SubscriptionStatus` | `SuperAdminBillingService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/quotas` | None | `ApiResponse<List<Map<String, Object>>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `EntitlementService` | **COMPLETE** |

---

### G. Order Creation & Payment Verification (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `POST` | `/api/super-admin/billing/orders` | `Map<String, Object>` (`planId`, `customerId`, `customerType`) | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Active plan ID required | `SuperAdminBillingService` | **PARTIAL** |
| `POST` | `/api/super-admin/billing/verify` | `Map<String, Object>` (`razorpay_order_id`, `razorpay_payment_id`, `razorpay_signature`) | `ApiResponse<PaymentTransactionEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | **Fail-closed**: Non-empty secret, order, payment, and HMAC signature | `SuperAdminBillingService` | **COMPLETE (SEC-01 CONTAINED)** |

---

### H. Invoices & Billing History (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/invoices` | None | `ApiResponse<List<InvoiceEntity>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/invoices/{id}/download` | None | Plain text download attachment | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid invoice ID | `SuperAdminBillingService` | **PARTIAL (PDF IN M08)** |
| `POST` | `/api/super-admin/billing/invoices/{id}/resend` | None | `ApiResponse<Void>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid invoice ID | `SuperAdminBillingService` | **COMPLETE** |

---

### I. Transactions & Refunds (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/transactions` | None | `ApiResponse<List<PaymentTransactionEntity>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/transactions/{id}` | None | `ApiResponse<PaymentTransactionEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid transaction ID | `SuperAdminBillingService` | **COMPLETE** |
| `POST` | `/api/super-admin/billing/refunds` | `Map<String, Object>` (`transactionId`, `amount`, `reason`) | `ApiResponse<RefundEntity>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Amount <= remaining balance; reason mandatory | `SuperAdminBillingService` | **PARTIAL (PROVIDER ADAPTER IN M09)** |
| `GET` | `/api/super-admin/billing/refunds` | None | `ApiResponse<List<RefundEntity>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **COMPLETE** |

---

### J. Settings & Schedulers (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/settings` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Secrets masked with `••••••••` | `SuperAdminBillingService` | **COMPLETE** |
| `PUT` | `/api/super-admin/billing/settings` | `Map<String, Object>` | `ApiResponse<Void>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Known setting keys | `SuperAdminBillingService` | **COMPLETE** |
| `POST` | `/api/super-admin/billing/renewals/process-due` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `SuperAdminBillingService` | **PARTIAL** |

---

### K. Analytics & Security Audit Trail (`SuperAdminBillingController`)

| Method | Endpoint Route | Request Body | Response Envelope / Data | Auth Requirement | Roles | Validation Rules | Responsible Service | Status |
|---|---|---|---|---|---|---|---|---|
| `GET` | `/api/super-admin/billing/analytics/overview` | None | `ApiResponse<BillingAnalyticsSummaryDTO>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingAnalyticsService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/analytics/revenue-chart` | None | `ApiResponse<List<RevenueTimeSeriesPointDTO>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingAnalyticsService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/analytics/plans-performance` | None | `ApiResponse<List<PlanPerformanceDTO>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingAnalyticsService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/analytics/metrics-pulse` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingAnalyticsService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/security/audit-logs` | Query params: `search`, `action`, `outcome`, `severity` | `ApiResponse<List<BillingAuditLogEntity>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingSecurityAuditService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/security/stats` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingSecurityAuditService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/security/audit-logs/export` | Query params: `search`, `action`, `outcome`, `severity` | CSV attachment | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingSecurityAuditService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/notifications/logs` | None | `ApiResponse<List<Map<String, Object>>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingNotificationService` | **COMPLETE** |
| `GET` | `/api/super-admin/billing/notifications/stats` | None | `ApiResponse<Map<String, Object>>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | None | `BillingNotificationService` | **COMPLETE** |
| `POST` | `/api/super-admin/billing/notifications/{id}/retry` | None | `ApiResponse<Void>` | JWT Bearer | `ADMIN`, `SUPER_ADMIN` | Valid log ID | `BillingNotificationService` | **COMPLETE** |
