# HirrApp Module 44: Independent Deployment Matrix

## 1. Architectural Principle: Build Independence vs. Deployment Independence

A critical finding established in Module 44 is the distinction between **build independence** and **deployment independence**:
- An artifact is **independently buildable** if Maven compiles its classes and packages its executable JAR from its module directory without unbuilt source dependencies.
- A service is **independently deployable** if and only if it can be released, restarted, scaled, or rolled back in production **without requiring a coordinated release or lockstep migration of other services, shared schemas, or synchronous dependencies**.

---

## 2. Service Deployment Independence Assessment

| Deployment Candidate | Default Port | Deployment Unit | Data Ownership Model | Runtime Dependencies | Release Independence Verdict | Justification & Blockers |
|---|---|---|---|---|---|---|
| **HirrApp Monolith Kernel** | `8080` (or `8081` behind Gateway) | Docker container / Systemd unit (`hyrrapp.jar`) | Owns primary PostgreSQL schema (`HyrrApp`) | PostgreSQL 16, Redis 7 (optional) | **PASS (Autonomous)** | Fully self-contained. Powers the complete recruitment lifecycle, ATS boards, outbox, and static UI assets. |
| **hyrrapp-gateway** | `8080` (Ingress) | Docker container (`hyrrapp-gateway-*.jar`) | Stateless (Zero database) | Downstream services via HTTP | **PASS (Autonomous)** | Decoupled reverse proxy. Routes `/api/v1/notifications` to notification service, `/api/v1/billing` to billing, remainder to core monolith. |
| **hyrrapp-notification-service** | `8082` | Docker container | Owns `notifications` & `inbox` tables | SMTP gateway / message broker | **PASS (Decoupled)** | Consumes outbox events via HTTP or Kafka; isolated schema. |
| **hyrrapp-billing-service** | `8083` | Docker container | Owns `billing_invoices` & `subscriptions` | Stripe webhook / Redis | **PASS (Decoupled)** | Independent data boundary; asynchronous webhook ingestion. |
| **hyrrapp-jobs-service** | `8093` | Docker container | Shared schema (`job_postings`, `companies`) | Core monolith / Company service | **PARTIAL (Coordinated)** | Database tables are currently co-owned with the monolith. Shared schema requires coordinated releases. |
| **hyrrapp-applications-service** | `8094` | Docker container | Shared schema (`job_applications`, `users`) | Jobs service (`8093`), Company service (`8086`) | **PARTIAL (Coordinated)** | Shares candidate user IDs, company authorization, and job validation with monolith. Independent DB not yet extracted. |
| **hyrrapp-interview-service** | `8089` | Docker container | Shared schema (`interviews`, `evaluations`) | Applications service (`8094`), Calendar API | **PARTIAL (Coordinated)** | Shared database schema with monolith ATS pipeline. |
| **hyrrapp-identity-service** | `8085` | Docker container | Shared schema (`users`, `roles`) | PostgreSQL | **PARTIAL (Coordinated)** | Monolith still authenticates directly against `users` table. Shared user database requires coordinated migration. |
| **hyrrapp-company-service** | `8086` | Docker container | Shared schema (`companies`, `company_members`) | PostgreSQL | **PARTIAL (Coordinated)** | Shared tenant authorization tables. |
| **hyrrapp-profile-service** | `8087` | Docker container | Shared schema (`candidate_profiles`) | Identity service | **PARTIAL (Coordinated)** | Profile data tightly coupled to candidate auth state. |
| **hyrrapp-governance-service** | `8092` | Docker container | Shared schema (`audit_logs`) | PostgreSQL | **PARTIAL (Coordinated)** | Central audit schema. |
| **hyrrapp-search-service** | `8091` | Docker container | Elasticsearch index | Jobs and Applications services | **PARTIAL (Coordinated)** | Index synchronization requires coordinated event stream. |
| **hyrrapp-messaging-service** | `8088` | Docker container | Shared schema (`messages`, `threads`) | WebSocket clients | **PARTIAL (Coordinated)** | Real-time chat integration shares monolith session state. |
| **hyrrapp-recommendation-service** | `8090` | Docker container | Isolated scoring read model | Core backend read replicas | **PARTIAL (Coordinated)** | Candidate matching depends on current monolith job/application data. |
| **hyrrapp-social-service** | `8095` | Docker container | Shared schema (`connections`) | Identity service | **PARTIAL (Coordinated)** | User graph references monolith `users` table. |

---

## 3. Production Deployment Verdict

HirrApp in its current architecture is **production-ready and deployable as a high-performance modular monolith** (`target/hyrrapp.jar`), with the option of running `hyrrapp-gateway`, `hyrrapp-notification-service`, and `hyrrapp-billing-service` as decoupled sidecar services via `docker-compose.microservices.yml`.

The recruitment domain (`hyrrapp-jobs-service` and `hyrrapp-applications-service`) is buildable independently, but for deployment safety must be released concurrently with the monolith kernel until separate database schemas are provisioned.

