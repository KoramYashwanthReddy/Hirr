# Module 29 — Security, Privacy, and Audit

## 1. Executive Summary

Billing and payment systems process sensitive financial telemetry and are subject to stringent regulatory compliance standards (PCI-DSS, SOC 2, ISO 27001, GDPR). Module 29 adheres to strict security, tenant isolation, and audit principles:
1. **Zero Raw Card Data**: No Primary Account Numbers (PANs), CVVs, or cardholder credentials ever enter or transit HirrApp backend services. Tokenization is handled exclusively by Razorpay.
2. **Tenant Boundary Enforcement**: Subscriptions and reconciliation actions are strictly isolated by `company_id`. Company admins cannot view or reconcile subscriptions of other companies.
3. **Role-Based Access Control (RBAC)**: Global reconciliation sweeps and webhook replays are restricted to `ROLE_SUPER_ADMIN`.
4. **Comprehensive Audit Trails**: Every state change, discrepancy healing, and manual replay is immutably recorded in `billing_subscription_reconciliation_audits`.

---

## 2. Multi-Tenant Authorization Model

```mermaid
flowchart TD
    Req[Incoming Reconciliation Request] --> T1{Is User Authenticated?}
    T1 -->|No| E401[401 Unauthorized]
    T1 -->|Yes| T2{Has Valid Role?}
    
    T2 -->|None| E403R[403 Forbidden: Insufficient Permissions]
    T2 -->|SUPER_ADMIN| SuperPath[Global / Cross-Tenant Allowed]
    
    T2 -->|COMPANY_ADMIN / RECRUITER| CompPath[Targeted Company Verification]
    CompPath --> T3{Is Caller Active Member of Target Company?}
    T3 -->|No| E403T[403 Forbidden: Cross-Tenant Access Denied]
    T3 -->|Yes| T4{Subscription Belongs to Company?}
    T4 -->|No| E404[404 Not Found / 403 Forbidden]
    T4 -->|Yes| ExecuteAction[Execute Targeted Reconciliation]
```

### 2.1 Endpoint Permission Matrix

| Endpoint | HTTP Method | Minimum Required Role | Tenant Isolation Enforcement |
|---|---|---|---|
| `/api/v1/billing/webhooks/razorpay` | POST | Anonymous (Public Ingress) | Verified via HMAC signature; internal tenant mapped from order |
| `/api/v1/billing/subscriptions/reconciliation/targeted` | POST | `ROLE_COMPANY_ADMIN` / `ROLE_SUPER_ADMIN` | Caller must be verified active member of request `companyId` |
| `/api/v1/billing/subscriptions/reconciliation/global` | POST | `ROLE_SUPER_ADMIN` | Platform-wide operation |
| `/api/v1/billing/subscriptions/reconciliation/audits/{subId}` | GET | `ROLE_COMPANY_ADMIN` / `ROLE_SUPER_ADMIN` | Subscription must belong to caller's company |
| `/api/v1/billing/subscriptions/reconciliation/webhooks/{id}/replay` | POST | `ROLE_SUPER_ADMIN` | Restricted to platform administrators |

---

## 3. Privacy & Data Minimization (PII / PCI-DSS)

- **PCI-DSS Scope Minimization**: HirrApp uses client-side Razorpay Checkout modals with hosted tokenization. Only provider tokens (`pay_*`, `order_*`, `sub_*`) are stored in HirrApp database tables.
- **Data Minimization in Raw Payloads**: Webhook payloads stored in `billing_webhook_events.raw_payload` contain transaction IDs and customer emails, but do not contain card numbers.
- **Masking in Logs**: Credit card details, webhook secrets, and customer personal phone numbers are masked using SLF4J log sanitizers (`careertrack_rzp_***`).

---

## 4. Immutable Reconciliation Audit Model

Every automated or manual action generates an immutable audit record:
- `company_id`: Tenant ID
- `subscription_id`: Primary key of affected subscription
- `previous_status`: Status before reconciliation
- `reconciled_status`: Status after reconciliation
- `discrepancy_type`: e.g. `PERIOD_EXPIRED`, `PENDING_DOWNGRADE_MATURED`, `MANUAL_REPLAY`
- `action_taken`: e.g. `EXPIRED_STATUS_APPLIED`, `DOWNGRADE_APPLIED`, `EVENT_REPLAYED`
- `details`: Human-readable summary of discrepancy and resolution
- `correlation_id`: W3C trace ID or generated UUID for end-to-end log correlation
- `triggered_by`: `AUTOMATED_RECONCILIATION_JOB`, `WEBHOOK`, or operator email e.g. `admin@acme.com`
- `created_at`: UTC timestamp of audit entry creation

