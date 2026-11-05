# HirrApp Service Ownership & Domain Boundary Matrix

## 1. Domain Governance Principles

In accordance with Module 01 architectural requirements, every business capability within HirrApp is assigned:
1. **Canonical Business Owner**: Exactly one service or module responsible for business rules and invariants.
2. **Authoritative Write Path**: Exactly one persistent store or schema authoritative for mutations.
3. **Explicit API / Event Contracts**: Synchronous HTTP/REST interfaces under `/api/v1/**` or asynchronous outbox event schemas.
4. **Explicit Dependency Directions**: Ingress flow through Edge Gateway, asynchronous notification/audit dispatch, and zero direct cross-domain SQL manipulation.

---

## 2. Business Capability Ownership Matrix

| Capability | Current Owner | Target Owner | Current Persistence | Public Interface | Dependencies | Decision & Strategy |
|:---|:---|:---|:---|:---|:---|:---|
| **Edge Ingress Routing** | `hyrrapp-gateway` | `hyrrapp-gateway` | None (Stateless) | `http://localhost:8080` (Reverse Proxy) | Downstream HTTP targets (Core, Billing, Notifications) | **EXTRACTED & VERIFIED**: Serves as single edge ingress perimeter, strips spoofed headers, blocks `/internal/**`. |
| **Notifications & Alerts** | `hyrrapp-notification-service` | `hyrrapp-notification-service` | `notification_events` (hyrrapp_services) | `/api/v1/notifications/**`, `/internal/notifications/**` | SMTP / Email provider, Outbox events | **EXTRACTED & VERIFIED**: Asynchronous multi-channel delivery worker. Candidate for standalone DB (`notification_db`) in Step 3. |
| **Billing & Commercial Plans** | `hyrrapp-billing-service` | `hyrrapp-billing-service` | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `/api/v1/billing/**`, `/api/subscription/**`, `/internal/billing/**` | Payment Gateways (Razorpay/Stripe), Core Backend (Company validation) | **EXTRACTED & VERIFIED**: Commercial invariant tiers (Free ₹1, Premium ₹5, Pro ₹15). Candidate for standalone DB (`billing_db`) in Step 3. |
| **Identity & Access Management (IAM)** | `hyrrapp` (`modules/auth`, `modules/identity`) | `hyrrapp-iam-service` | `users`, `user_roles`, `refresh_tokens` | `/api/auth/**`, `/api/users/**` | PostgreSQL, Redis (OTP / session) | **MODULAR MONOLITH KERNEL**: Keep in core platform kernel until Step 6. Exposes JWT verification contracts. |
| **Company & Tenant Management** | `hyrrapp` (`modules/company`) | `hyrrapp-company-service` | `companies`, `company_members`, `company_verification` | `/api/company/**`, `/api/v1/verification/**` | IAM, PostgreSQL | **MODULAR MONOLITH KERNEL**: Multi-tenant hierarchy and verification state machine. Retained in Core. |
| **Job Management & Dynamic Forms** | `hyrrapp` (`modules/jobs`) | `hyrrapp-job-service` | `job_postings`, `dynamic_forms`, `job_skills` | `/api/jobs/**`, `/api/v1/jobs/**` | Company, IAM, PostgreSQL | **MODULAR MONOLITH KERNEL**: Write-heavy marketplace aggregate. Scheduled for extraction in Step 8. |
| **Candidate Profiles & Resumes** | `hyrrapp` (`modules/candidate`, `modules/user`) | `hyrrapp-profile-service` | `user_profiles`, `resumes`, `skills`, `education` | `/api/profile/**`, `/api/v1/profile/**` | Local document storage, IAM | **MODULAR MONOLITH KERNEL**: Rich personal and professional profiles. Candidate for Step 8 extraction. |
| **Job Applications & Ledger** | `hyrrapp` (`modules/application`) | `hyrrapp-application-service` | `job_applications`, `application_status_history`, `application_submission_ledger` | `/api/applications/**`, `/api/v1/applications/**` | Jobs, Candidate, Notifications | **MODULAR MONOLITH KERNEL**: Application lifecycle state machine and idempotency ledger. Scheduled for Step 8 extraction. |
| **Recruitment Pipeline & Kanban** | `hyrrapp` (`modules/application`, `modules/recruiter`) | `hyrrapp-recruitment-service` | `recruitment_stages`, `stage_transitions` | `/api/recruiter/**`, `/api/v1/pipeline/**` | Applications, Company | **MODULAR MONOLITH KERNEL**: Pipeline stage transitions and recruiter review workflows. |
| **Interview Scheduling & Calendar Sync** | `hyrrapp` (`modules/interview`, `modules/calendar`) | `hyrrapp-calendar-service` | `interviews`, `calendar_events`, `interviewer_availability` | `/api/interviews/**`, `/api/calendar/**` | Applications, External Google/Microsoft Calendar | **MODULAR MONOLITH KERNEL**: Retained in Core kernel with OAuth integration adapters. |
| **Recommendations & Scoring** | `hyrrapp` (`modules/recommendation`) | `hyrrapp-recommendation-service` | `recommendation_scores`, `user_profile_recommendation_states` | `/api/v1/recommendations/**` | Jobs, Profiles, In-memory scoring | **MODULAR MONOLITH KERNEL**: Vector and skill similarity engine; read model projection. |
| **Search & Discovery** | `hyrrapp` (`modules/search`) | `hyrrapp-search-service` | Relational text queries (Target: OpenSearch index) | `/api/v1/search/**` | Job Postings, PostgreSQL | **MODULAR MONOLITH KERNEL**: Retained in Core kernel; will transition to event-fed search index in Step 8. |
| **Platform Governance & SuperAdmin** | `hyrrapp` (`modules/superadmin`) | `hyrrapp-admin-service` | `audit_logs`, `platform_metrics`, `feature_flags` | `/api/super-admin/**`, `/api/admin/**` | Core platform modules | **MODULAR MONOLITH KERNEL**: System administrative controls and audit log query engine. |
| **External Integrations & Webhooks** | `hyrrapp` (`modules/integration`, `modules/webhook`) | `hyrrapp-integration-service` | `webhook_subscriptions`, `webhook_deliveries_log` | `/api/v1/integrations/**` | Outbox events, HTTP clients | **MODULAR MONOLITH KERNEL**: Outbound webhook delivery and partner ATS ingestion. |

---

## 3. Transitional Database Architecture Policy

1. **Shared Database Instance (Transitional Phase)**:
   - In the multi-service Docker Compose environment (`docker-compose.microservices.yml`), `hyrrapp-core-backend`, `hyrrapp-billing-service`, and `hyrrapp-notification-service` currently connect to `hyrrapp_services` on port 5433.
   - This shared instance is strictly a **transitional deployment topology**.
2. **Strict Single-Writer Logical Enforcement**:
   - `hyrrapp-notification-service` is the sole writer for `notification_events` and `webhook_deliveries`.
   - `hyrrapp-billing-service` is the sole writer for `billing_plans`, `company_subscriptions`, `billing_invoices`, and `payment_records`.
   - The Core Monolith possesses zero write permissions to billing or notification tables.
3. **Database-per-Service Target (Step 3 Roadmap)**:
   - Full physical database separation (`billing_db`, `notification_db`, `core_db`) with independent Flyway migration streams will be executed in **Step 3 (Data Ownership & Migrations)**.
   - Dual-writes and distributed two-phase commits are expressly forbidden.
