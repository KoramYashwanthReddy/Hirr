# MODULE 57: MONOLITH DECOMMISSIONING REGISTER & DEPENDENCY AUDIT

**Document ID:** HIRR-M57-DECOM-001  
**Project:** HirrApp Enterprise Recruitment Platform  
**Scope:** Modular Monolith Core (`careertrack-backend`)  
**Authorization Notice:** **NO MONOLITH CODE, SCHEMA, OR TABLES ARE AUTHORIZED FOR DELETION IN THIS MODULE.**  

---

## 1. Decommissioning Governance Principles

Per **Phase 15 Guidelines & Phase 20 Safeguards**:
1. No monolith code, controllers, repositories, or database tables may be deleted merely because a replacement service exists.
2. Decommissioning requires a verified 30-day soak period with 100% traffic on the new service, zero telemetry calls to legacy endpoints, and explicit human Change Advisory Board (CAB) approval.
3. Every component remains categorized under strict governance statuses:
   * **NOT ASSESSED**: Dependency audit not yet performed.
   * **IN PROGRESS**: Active dependencies, shared database tables, or incomplete traffic migration exist.
   * **READY FOR REVIEW**: Technical prerequisites met, awaiting human authorization.
   * **APPROVED**: Human release authority has signed decommissioning order.
   * **DECOMMISSIONED**: Code and resources safely removed in an authorized release.

---

## 2. Legacy Component Decommissioning Register

| Legacy Monolith Component | Replacement Candidate Service | Known Consumers | Remaining Monolith Dependencies | Traffic Migration Status | Data Ownership Status | Decommissioning Status | Decommissioning Verdict & Blocking Reasons |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`com.hyrrapp.modules.auth`** | `hyrrapp-identity-service` | Web UI, Mobile API, Recruiter Portal | `UserRepository` shared with company & profile modules | 0% (Monolith primary) | **Shared** (`users` table) | **IN PROGRESS** | **BLOCKED:** Active monolith controllers, shared user table, session tokens. |
| **`com.hyrrapp.modules.profile`** | `hyrrapp-profile-service` | Candidate dashboard, Recruiter search | `CandidateProfileEntity` has direct FK to `JobApplication` | 0% | **Shared** (`candidate_profiles`) | **IN PROGRESS** | **BLOCKED:** Cross-module entity relationships with job applications. |
| **`com.hyrrapp.modules.company`** | `hyrrapp-company-service` | Recruiter admin, Company owner portal | `CompanyEntity` has 1:N relationship with `JobPostingEntity` | 0% | **Shared** (`companies`, `company_users`) | **IN PROGRESS** | **BLOCKED:** Direct JPA join with job management engine. |
| **`com.hyrrapp.modules.job`** | `hyrrapp-search-service` / Monolith Core | Job search UI, Candidate apply flow | Root entity for applications, interviews, dynamic forms | 0% | **Shared Core** (`job_postings`) | **NOT ASSESSED** | **RETAIN AS CORE:** Central recruitment engine remains in monolith. |
| **`com.hyrrapp.modules.application`**| `hyrrapp-interview-service` / Monolith Core | Candidate apply, Recruiter ATS board | Direct foreign keys to candidate, job, and interview tables | 0% | **Shared Core** (`job_applications`) | **NOT ASSESSED** | **RETAIN AS CORE:** Core applicant tracking system. |
| **`com.hyrrapp.modules.notification`**| `hyrrapp-notification-service` | Email sender, Application status alerts | Notification event publisher in monolith services | 0% (Monolith primary) | **Isolated** (Dedicated tables) | **IN PROGRESS** | **ELIGIBLE FOR PILOT:** Can run in shadow mode once Kafka outbox is enabled. |
| **`com.hyrrapp.modules.billing`** | `hyrrapp-billing-service` | Stripe webhook listener, Subscription check | Direct database check in `SecurityExpressionService` | 0% | **Shared** (`subscriptions`, `companies`) | **IN PROGRESS** | **BLOCKED:** Entitlement checks embedded in monolith security layer. |
| **`com.hyrrapp.modules.calendar`** | `hyrrapp-interview-service` | Interview scheduler, Recruiter calendar | Direct database link to `InterviewEntity` | 0% | **Shared** (`interviews`, `schedules`) | **IN PROGRESS** | **BLOCKED:** Scheduled interview status updates depend on local DB. |

---

## 3. Monolith Dependency Static Analysis Findings

An inspection of the Spring Boot dependency graph inside `careertrack-backend` confirms:
1. **Internal Method Invocations:** Over 45 cross-module Java service-to-service method calls (e.g., `JobServiceImpl` calling `CompanyService.getCompanyById()` directly in-memory).
2. **JPA Entity Graphs:** Over 18 bidirectional `@OneToMany` and `@ManyToOne` Hibernate associations across domain packages.
3. **Scheduled Spring Tasks:** `@Scheduled` cron jobs (e.g., `SubscriptionExpirationJob`, `VerificationReminderJob`, `DailyDigestJob`) running inside the monolith JVM that query shared tables directly.

---

## 4. Decommissioning Prerequisites & Checklist

Before any legacy monolith package can be transitioned from `IN PROGRESS` to `READY FOR REVIEW`:
* [ ] **Eliminate In-Memory Service Calls:** Replace local Java interface calls with asynchronous Kafka events or REST/gRPC client calls.
* [ ] **Sever Database Joins:** Remove `@ManyToOne` entity relationships crossing domain boundaries; replace with UUID value objects.
* [ ] **Externalize Cron Tasks:** Move background scheduled workers to Kubernetes CronJobs or standalone worker pods.
* [ ] **Zero Ingress Telemetry:** Verify 30 continuous days of 0 requests to monolith legacy endpoints via Prometheus/Grafana metrics.
* [ ] **Change Advisory Board Approval:** Obtain signed authorization from Architecture, Security, and Engineering Leadership.

**Conclusion:** Zero legacy monolith components are currently approved for decommissioning. The modular monolith must remain the operational backbone of HirrApp while microservices are piloted conservatively.
