# Module 01: Dependency and Data Ownership Audit

## 1. Executive Summary

This document evaluates the dependency topology and data ownership structure of HirrApp. It distinguishes between the decoupled architecture achieved within the **Services Aggregator (`services/`)** and the in-process coupling present within the **Monolithic Kernel (`src/main/java`)**.

---

## 2. Maven Dependency Topology

```
                       +-----------------------------+
                       |    hyrrapp-services-pom     | (Aggregator)
                       +-----------------------------+
                                      │
            ┌─────────────────────────┴────────────────────────┐
            ▼                                                  ▼
+──────────────────────────+                       +──────────────────────────+
|      hyrrapp-common      |                       |   Root pom.xml (Kernel)  |
| (Zero Persistence, Envs) |                       | (32 In-Process Domains)  |
+──────────────────────────+                       +──────────────────────────+
            ▲
            │ (Strict Downstream Dependency Only)
 ┌──────────┼──────────┬──────────┬──────────┬──────────┬──────────┐
 │          │          │          │          │          │          │
Gateway  Identity   Profile    Company      Jobs   Applications Interview
 (8080)   (8084)     (8085)     (8086)     (8087)     (8088)     (8089)
 │          │          │          │          │          │          │
Social   Messaging Recommend.   Search   Governance Notif.     Billing
 (8090)   (8091)     (8092)     (8093)     (8094)    (8082)     (8083)
```

### Maven Isolation Invariants (Verified):
1. **Zero Sibling Dependencies**: Extracted microservices (`services/*`) have zero `<dependency>` tags pointing to each other.
2. **Zero Monolith Dependencies**: No microservice in `services/*` imports `com.hyrrapp:hyrrapp`.
3. **Zero Circular Dependencies**: The Maven build order is strictly hierarchical, starting with `hyrrapp-common` and compiling child services in parallel/linear succession.

---

## 3. Domain Dependency Matrix (Monolithic Kernel)

In the monolith (`src/main/java/com/hyrrapp/modules`), modules interact directly in-process. The matrix below highlights direct cross-domain Java class injections and repository usages:

| Calling Domain | Target: Auth / IAM | Target: Company | Target: Jobs | Target: Applications | Target: Interviews | Target: Billing | Target: Notifications | Target: EventBus |
|:---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|:---:|
| **Auth / IAM** | — | Logical ID | — | — | — | Logical ID | Direct Call | Direct Call |
| **Company** | Injected | — | Logical ID | — | — | Direct Call | Direct Call | Direct Call |
| **Jobs** | Injected | Direct Join | — | Foreign Key | — | Direct Call | Direct Call | Direct Call |
| **Applications** | Injected | Direct Join | Direct Join | — | Logical ID | — | Direct Call | Direct Call |
| **Interviews** | Injected | Logical ID | Logical ID | Direct Join | — | Direct Call | Direct Call | Direct Call |
| **Billing** | Injected | Logical ID | — | — | — | — | Direct Call | Direct Call |
| **Notifications** | Injected | Logical ID | — | — | — | — | — | Consumer |
| **Recruitment** | Injected | Direct Join | Direct Join | Direct Join | Direct Join | Direct Call | Direct Call | Direct Call |

---

## 4. Cross-Domain Repository & Entity Dependencies

### Verified Coupling in Monolith:
1. **`com.hyrrapp.modules.application` -> `com.hyrrapp.modules.jobs.repository.JobPostingRepository`**:
   - In `ApplicationSubmissionServiceImpl.java`, the application submission engine directly injects `JobPostingRepository` to check job status and expiration.
   - *Microservice Migration Constraint*: In `hyrrapp-applications-service`, this is refactored to call `GET /internal/v1/jobs/{id}/submission-eligibility` on `hyrrapp-jobs-service` using HMAC authentication.
2. **`com.hyrrapp.modules.jobs` -> `com.hyrrapp.modules.billing.service.EntitlementEvaluationService`**:
   - In `JobLifecycleServiceImpl.java`, publishing a job directly invokes the billing module to verify and decrement posting credits.
   - *Microservice Migration Constraint*: In `hyrrapp-jobs-service`, this is refactored to invoke `POST /internal/v1/billing/quotas/consume` on `hyrrapp-billing-service`.
3. **`com.hyrrapp.modules.interview` -> `com.hyrrapp.modules.application.repository.JobApplicationRepository`**:
   - In `InterviewSchedulingServiceImpl.java`, scheduling checks whether the candidate is currently in the `INTERVIEW` stage.
   - *Microservice Migration Constraint*: In `hyrrapp-interview-service`, this query is performed via internal REST contract or published domain event.

---

## 5. Database Schema & Data Ownership Analysis

### Authoritative Table Ownership Mapping:

| Bounded Context | Authoritative Database Tables Owned | Read-Only Consumers | Write Access Violations (Monolith) |
|:---|:---|:---|:---|
| **Identity & IAM** | `users`, `user_credentials`, `identity_providers`, `refresh_tokens`, `external_identities` | All domains | Multiple services update `users` directly (e.g. Profile, Onboarding). |
| **Company & Tenancy** | `companies`, `company_members`, `company_verifications`, `workspaces`, `locations` | Jobs, Apps, Billing | Jobs module joins directly on `companies` for verification checks. |
| **Jobs** | `job_postings`, `job_categories`, `job_skills`, `job_form_templates`, `job_benefits` | Apps, Recommendations | Analytics module performs raw SQL queries across `job_postings`. |
| **Applications** | `job_applications`, `application_stages`, `application_answers`, `application_audits` | Recruiter, Interviews | Interview service inspects `job_applications` table directly. |
| **Interviews** | `interviews`, `interview_participants`, `interviewer_availabilities`, `scorecards` | Applications, Calendar | Monolith recruitment workflow queries `scorecards` directly. |
| **Billing & Subscriptions** | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records`, `feature_catalog` | Super Admin, Jobs | Workspace usage service directly modifies subscription quotas. |
| **Notifications** | `notification_events`, `user_notifications`, `notification_preferences`, `webhook_deliveries` | None | Event consumers insert records directly into `notification_events`. |
| **Platform Governance** | `platform_audit_logs`, `feature_flags`, `tenant_feature_overrides`, `migration_ledger_records` | Security, Auditing | Append-only single writer enforced via HMAC hash-chaining. |

### Shared Table & Physical Foreign Key Risks:
- In `src/main/resources/schema.sql`, 346 tables reside in a single SQL namespace (`public`).
- Foreign key constraints:
  - `fk_job_postings_company_id`: `job_postings.company_id` -> `companies.id`
  - `fk_job_applications_job_id`: `job_applications.job_id` -> `job_postings.id`
  - `fk_job_applications_candidate_id`: `job_applications.candidate_id` -> `users.id`
  - `fk_interviews_application_id`: `interviews.application_id` -> `job_applications.id`
- *Extraction Requirement*: Before physical database separation, these physical constraints must be converted into logical scalar IDs (`companyId: Long`, `jobId: Long`, `candidateId: Long`) with application-level referential integrity checks.

---

## 6. Circular Dependencies and Shared State

### Circular Dependency Audit:
- **Java Package Level**: No strict circular dependencies exist between `src/main/java/com/hyrrapp/common` and `modules`. Within `com.hyrrapp.modules`, bidirectional references between `application` and `recruitment` exist through shared service interfaces.
- **Spring Bean Level**: Spring Boot 4.1.1 disables circular bean references by default (`spring.main.allow-circular-references: false`). The clean startup of both the monolith and all 15 services confirms zero runtime Spring circular bean injections.

### Shared Mutable State:
- **Redis Shared Keys**: All services in `docker-compose.microservices.yml` target a shared Redis instance. Cache keys use prefixes (`hirr:cache:hirr_jobs`, `hirr:lock:job_publish:*`), preventing collision. However, key naming discipline must be strictly enforced to avoid cross-service cache corruption.

---

## 7. Candidate Migration Boundaries for Roadmap Modules

Based on observed coupling and data ownership, the recommended service extraction boundaries are:

1. **Phase 1: Edge & Security Perimeter** (Modules 2–12):
   - Solidify `hyrrapp-gateway` ingress routing.
   - Externalize `hyrrapp-identity-service` and JWT validation.
2. **Phase 2: Commercial & Notification Satellites** (Modules 13–24):
   - Fully decouple `hyrrapp-billing-service` and `hyrrapp-notification-service` to dedicated database schemas.
   - Replace in-process billing checks with resilient internal REST / circuit breaker clients.
3. **Phase 3: Core Domain Extraction** (Modules 25–40):
   - Extract `hyrrapp-jobs-service` and `hyrrapp-company-service`.
   - Refactor physical foreign keys to logical scalar IDs.
   - Extract `hyrrapp-applications-service` and `hyrrapp-interview-service`.
4. **Phase 4: Intelligence, Governance & Monolith Retirement** (Modules 41–50):
   - Extract `hyrrapp-recommendation-service`, `hyrrapp-search-service`, and `hyrrapp-governance-service`.
   - Transition `EnterpriseEventBus` to production Kafka topics.
   - Decommission monolithic kernel (`com.hyrrapp:hyrrapp`).

