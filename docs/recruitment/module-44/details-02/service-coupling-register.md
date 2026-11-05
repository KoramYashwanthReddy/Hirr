# HirrApp Module 44: Service Coupling & Dependency Register

## 1. Overview & Coupling Dimensions

This register catalogs the architectural dependencies between the HirrApp core monolith and the extracted candidate services in `services/`. 

Coupling is evaluated across four distinct dimensions:
1. **Shared Code & Library Coupling:** Binary dependencies on `hyrrapp-common`.
2. **Database & Schema Coupling:** Direct access to shared PostgreSQL database tables.
3. **Synchronous Runtime Coupling:** Blocking HTTP / REST dependencies across service boundaries.
4. **Asynchronous & Messaging Coupling:** Transactional Outbox and domain event contracts.

---

## 2. Service Coupling Register

| Dependency Pair / Boundary | Coupling Type | Coupling Description | Severity / Classification | Impact on Independent Deployment | Remediation Strategy |
|---|---|---|---|---|---|
| **All Services $\to$ hyrrapp-common** | Shared Code | Shared DTOs, W3C trace context, security utilities, and exception hierarchy. | **Acceptable and Documented** | None. Handled via standard Maven dependency versioning (`0.0.1-SNAPSHOT`). | Keep `hyrrapp-common` backwards-compatible; semantic versioning. |
| **Applications Service $\to$ PostgreSQL `job_postings` table** | Database Coupling | `hyrrapp-applications-service` queries `job_postings` table to validate job status, application limits, and deadline. | **Blocking Independent Deployment** | Requires coordinated releases when schema changes occur. | Replace direct SQL access with cached HTTP call to `hyrrapp-jobs-service` (`GET /api/v1/jobs/{id}`). |
| **Applications Service $\to$ PostgreSQL `users` table** | Database Coupling | Foreign key relationship linking `job_applications.user_id` to `users.id`. | **Acceptable but Requiring Coordinated Deployment** | Foreign key constraints prevent independent database migration or dropping of tables. | Use surrogate `userId` UUIDs; decouple foreign key constraints per Module 05 data ownership rules. |
| **Applications Service $\to$ Jobs Service** | Synchronous Runtime | HTTP client call `JOBS_SERVICE_URL` to fetch dynamic job form schema. | **Acceptable and Documented** | Requires `hyrrapp-jobs-service` to be accessible during application submission. | Graceful fallback or client-side caching with 5-minute TTL. |
| **Applications Service $\to$ Company Service** | Synchronous Runtime | HTTP client call `COMPANY_SERVICE_URL` for recruiter authorization verification. | **Acceptable and Documented** | Requires company service responsiveness during status transitions. | Ingest JWT claims containing company roles directly to avoid runtime RPC calls. |
| **Jobs Service $\to$ PostgreSQL `companies` table** | Database Coupling | Direct read of `companies` table to populate company branding and verification status on job posts. | **Blocking Independent Deployment** | Shared database prevents isolating Jobs DB. | Replace direct query with event-driven local read model (`CompanySummaryReadModel`). |
| **Recruitment Outbox $\to$ Notification Service** | Asynchronous Event | Domain event `job_application.status_changed` dispatched via outbox to notification service. | **Acceptable and Documented** | Fully decoupled via `EventEnvelope` and asynchronous polling. | Zero blocking runtime dependency; retryable via outbox. |
| **Core Monolith $\to$ Gateway Reverse Proxy** | Runtime Routing | `hyrrapp-gateway` terminates TLS on port 8080 and forwards requests to monolith on port 8081. | **Acceptable and Documented** | Gateway is stateless and can be deployed or restarted independently. | Gateway route registry handles blue-green and zero-downtime cutover. |

---

## 3. Summary of Blockers to Full Microservices Split

The primary remaining blocker preventing true autonomous microservices deployment of the recruitment domain is **shared schema ownership**:
- In the monolithic codebase, transactions span across `job_applications`, `application_status_history`, `job_postings` (applications counter increment), and `outbox_events` in a single atomic PostgreSQL transaction.
- Splitting this into isolated microservice databases requires distributed Saga orchestration (`SagaOrchestrator` per Module 31) to handle rollbacks if counter increments or notification creation fail.
- **Production Recommendation:** Retain monolithic deployment for recruitment until database schema extraction is approved in Module 45 / Module 57 cutover governance.

