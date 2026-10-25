# SERVICE IDENTITY REGISTRY

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Scope:** Verified and Candidate Microservice Workload Identities  

---

## 1. Registry Principles

1. **Explicit Identity:** Every workload making internal HTTP or messaging calls MUST possess a registered canonical service name.
2. **No Wildcard Impersonation:** Services cannot emit requests as another workload.
3. **Owner Accountability:** Every service has a designated owning team responsible for credential rotation and operational behavior.

---

## 2. Active & Extracted Service Identities

| Service Identity | Status | Owner Domain | Primary Responsibility | Permitted Inbound Endpoints | Outbound Destinations |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` / `hirrapp-gateway` | **ACTIVE** | Infrastructure / API Platform | Ingress routing, JWT validation, header sanitization, SSL termination | None (Ingress only) | `hirrapp-monolith`, `hyrrapp-billing-service`, `hyrrapp-notification-service` |
| `hirrapp-monolith` / `hirrapp-core` | **ACTIVE** | Legacy Core Monolith | Candidate monolith containing user, job, company, application modules | `/api/**`, `/internal/**` | `hyrrapp-billing-service`, `hyrrapp-notification-service` |
| `hyrrapp-billing-service` / `hirrapp-billing` | **ACTIVE** | Billing & Subscriptions | Entitlements, plans, payments, invoicing, quota enforcement | `/internal/billing/**`, `/api/v1/billing/**` | `hyrrapp-notification-service` |
| `hyrrapp-notification-service` / `hirrapp-notification` | **ACTIVE** | Notifications & Alerts | Email, SMS, in-app alerts, outgoing webhook delivery | `/internal/notifications/**`, `/api/v1/notifications/**` | External Email/SMS/Webhook Gateways |
| `hirrapp-worker` / `hyrrapp-worker` | **ACTIVE** | Scheduled Jobs & Batch | Background batch reconciliation and sync | None | `hyrrapp-billing-service`, `hirrapp-monolith` |
| `hirrapp-jobs` / `hyrrapp-jobs` | **ACTIVE (In Monolith)** | Job Management | Job postings, requirements, dynamic form schemas | `/api/v1/jobs/**` | `hyrrapp-billing-service` (entitlements) |
| `hirrapp-interview` / `hyrrapp-interview` | **ACTIVE (In Monolith)** | Interview Pipeline | Interview scheduling, interviewer feedback | `/api/v1/interviews/**` | `hyrrapp-notification-service` (invites) |

---

## 3. Candidate Future Microservices (Planned Modules)

The following services are planned in subsequent migration modules and registered for forward compatibility:
* `hirrapp-company` / `hyrrapp-company`: Workspace & company tenant management.
* `hirrapp-candidate` / `hyrrapp-candidate`: Candidate profiles and resume management.
* `hirrapp-auth` / `hyrrapp-auth`: Centralized identity provider & IAM service.
* `hirrapp-search` / `hyrrapp-search`: Full-text job and candidate indexing.
* `hirrapp-analytics` / `hyrrapp-analytics`: Platform telemetry and reporting.
