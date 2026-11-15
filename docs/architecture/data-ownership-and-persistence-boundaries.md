# Service-Owned Databases, Data Isolation & Persistence Boundaries

## 1. Executive Summary

This architecture document formally specifies the data ownership model, persistence boundaries, and cross-domain integration rules for the HirrApp recruitment and enterprise support platform.

In alignment with **ADR-0001 (Modular Monolith Baseline)**:
1. **Logical and Schema Boundaries within Shared PostgreSQL:** HirrApp enforces strict logical package-level and table-level data ownership within a single, highly available PostgreSQL 16 cluster. Physically provisioning 20+ separate database instances for modular monolith domains is rejected due to severe connection pool fragmentation, distributed transaction hazards, operational complexity, and infrastructure overhead without availability or scaling benefits.
2. **Explicit Data Ownership:** Each domain has an authoritative owner package that is solely responsible for modifying its designated tables. Bypassing application services with direct cross-domain SQL joins or repository calls is strictly prohibited.
3. **Cross-Domain Integration Contracts:** Legitimate cross-domain reads are mediated through explicit in-process service facades (e.g. `JobDetailsService`) or asynchronous domain events (e.g. `billing.subscription.activated`).

---

## 2. Authoritative Data Ownership Matrix

| Domain Identifier | Business Domain | Authoritative Owner | Core Tables Owned | Cross-Domain Access Pattern |
| :--- | :--- | :--- | :--- | :--- |
| `DOM-AUTH-IDENTITY` | Authentication & Identity | `com.hyrrapp.modules.auth` | `users`, `hyrr_users`, `user_roles`, `refresh_tokens` | `UserPrincipal`, `JwtAuthenticationFilter` |
| `DOM-COMPANY-WORKSPACE` | Company & Tenancy | `com.hyrrapp.modules.company` | `companies`, `company_members`, `company_workspaces` | `TenantContextHolder`, `TenantAuthorizationService` |
| `DOM-JOBS-RECRUITMENT` | Jobs & Requirements | `com.hyrrapp.modules.jobs` | `jobs`, `job_details`, `job_requirements`, `job_forms` | `JobDetailsService`, DomainEvent: `job.published` |
| `DOM-APPLICATIONS-LIFECYCLE` | Applications & Pipeline | `com.hyrrapp.modules.application`| `job_applications`, `application_stages`, `resumes` | `ApplicationLifecycleEngine`, Event: `application.submitted` |
| `DOM-BILLING-MONETIZATION` | Billing & Subscriptions | `com.hyrrapp.modules.billing` | `subscriptions`, `plans`, `invoices`, `payments` | `EntitlementEvaluationService`, Event: `subscription.activated` |
| `DOM-SUPPORT-CORE` | Support & Tickets | `com.hyrrapp.modules.support` | `support_tickets`, `support_conversations`, `sla_clocks` | `SupportTicketService` (Planned Module 21) |
| `DOM-TRUST-SAFETY` | Trust & Safety | `com.hyrrapp.modules.trust` | `fraud_assessments`, `authenticity_reports` | Reverse-proxy facade (`/api/v1/trust-safety/**`) |

---

## 3. Cross-Domain Dependency Governance

Direct foreign-key joins across domain boundaries can create hidden, tightly coupled failure domains. Cross-domain interactions must strictly comply with the following mechanisms:

```
┌─────────────────────────────────┐                 ┌─────────────────────────────────┐
│ DOM-APPLICATIONS-LIFECYCLE      │                 │ DOM-JOBS-RECRUITMENT            │
│ (job_applications)              ├────────────────►│ (jobs, job_details)             │
│                                 │  In-Process Facade│                                 │
└─────────────────────────────────┘ (JobDetailsService)└─────────────────────────────────┘
                 │                                                   │
                 │                                                   │
                 ▼                                                   ▼
┌─────────────────────────────────────────────────────────────────────────────────────┐
│ DOM-COMPANY-WORKSPACE (companies, company_members)                                  │
│ - Tenant Context Partitioning via TenantContextHolder (company_id)                  │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 4. Multi-Tenant Data Isolation & Security

1. **Company Tenant Scoping:**
   - All multi-tenant tables contain an indexed `company_id` column referencing the authoritative `companies` table.
   - Queries are automatically scoped using `TenantContextHolder.getCompanyId()`, preventing IDOR cross-tenant data leaks.
2. **DTO Decoupling Boundary:**
   - Spring Data JPA entities must **never** be serialized directly into REST API responses or event payloads.
3. **Data Sensitivity Classifications:**
   - `PII_CONFIDENTIAL`: Passwords, personal email addresses, candidate phone numbers.
   - `FINANCIAL_HIGHLY_RESTRICTED`: Payment transaction receipts, customer payment tokens.
   - `CONFIDENTIAL_SECURITY_AUDIT`: Authenticity risk scores, fraud flags.

---

## 5. Verification & Acceptance

The data ownership matrix is cataloged in [data-ownership-matrix.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/data-ownership-matrix.json) and inspected via the **HirrApp Data Ownership & Persistence Architecture Center** frontend dashboard.

