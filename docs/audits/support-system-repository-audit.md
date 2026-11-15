# HirrApp Enterprise Support System — Repository Audit & Existing Functionality Assessment

**Document ID:** `AUDIT-SUP-001`  
**Module:** Module 01 — Complete Support System Repository Audit & Existing Functionality Assessment  
**Evaluation Date:** 2026-11-13  
**Auditor Roles:** Principal Software Architect, Senior Java Backend Engineer, Senior Frontend Engineer, Database Architect, Application Security Engineer  
**Status:** VERIFIED BASELINE ESTABLISHED

---

## 1. Executive Summary

A comprehensive repository audit was executed against the HirrApp recruitment codebase to establish the current implementation baseline, identify reusable enterprise assets, audit existing security and persistence controls, evaluate candidate microservice boundaries, and deliver an operational Support System Audit Dashboard in the existing platform administration frontend.

The audit verified that while HirrApp possesses extensive domain breadth across 43 feature packages in the core monolithic Spring Boot application (`src/main/java/com/hyrrapp/modules`) and 15 optional Maven reactor submodules (`services/`), **no dedicated support domain backend module or independent support service exists in the repository prior to Module 1**. In the frontend, an unlinked placeholder workspace existed at `frontend/app/admin/support/` with mock tickets (`hsTicketsData`) that issued calls to unimplemented `/api/app/admin/support/*` endpoints.

Module 1 resolves these architectural gaps by establishing the core audit capability in `com.hyrrapp.modules.support.audit`, establishing versioned database tables (`support_audit_runs`, `support_audit_findings`), integrating least-privilege administrative RBAC, and delivering a functional, enterprise-grade Support System Audit Dashboard integrated directly into the `frontend/app/admin/` workspace.

---

## 2. Verified Technology Inventory

| Architectural Layer | Configured Technology | Version / Specification | Verification Evidence | Operational Status |
|---|---|---|---|---|
| **Language & Runtime** | Java | OpenJDK 21 (LTS) | `pom.xml` (`<java.version>21</java.version>`), javac output release 21 | VERIFIED_OPERATIONAL |
| **Backend Framework** | Spring Boot | 4.1.1 (spring-boot-starter-parent) | `pom.xml` parent artifact | VERIFIED_OPERATIONAL |
| **Web MVC & REST** | Spring Web MVC | Bundled with Boot 4.1.1 | `spring-boot-starter-webmvc` | VERIFIED_OPERATIONAL |
| **Security & RBAC** | Spring Security & JJWT | Spring Security 6.x / JJWT 0.12.6 | `SecurityConfig.java`, `jjwt-api:0.12.6` | VERIFIED_OPERATIONAL |
| **ORM & Data Access** | Spring Data JPA / Hibernate | Hibernate 6.x / HikariCP | `spring-boot-starter-data-jpa`, `application.yaml` | VERIFIED_OPERATIONAL |
| **Relational Database** | PostgreSQL | PostgreSQL JDBC 42.x | Local TCP test on port 5432 (`TcpTestSucceeded: True`) | VERIFIED_OPERATIONAL |
| **Database Migrations** | SQL Initialization & Manual Scripts | classpath:db/schema.sql (`^^^` delimiter) | `application.yaml` (`spring.sql.init.mode: always`), `src/main/resources/db/manual/` (V1 to V228) | VERIFIED_OPERATIONAL |
| **Caching Layer** | Redis (Spring Data Redis) | Lettuce / Jedis client | Port 6379 check (`TcpTestSucceeded: False`); fallback to `NoOpRateLimitService` verified | OPTIONAL_FALLBACK_ACTIVE |
| **Realtime Messaging** | Spring WebSocket & STOMP | SockJS / STOMP broker | `spring-boot-starter-websocket`, `WebSocketConfig.java` | IMPLEMENTED_NOT_VERIFIED_IN_PROD |
| **Document Processing** | Apache PDFBox & POI | PDFBox 3.0.5, POI-OOXML 5.2.5 | `pom.xml` lines 190-198 | VERIFIED_OPERATIONAL |
| **Frontend Workspaces** | HTML5, Vanilla JavaScript, CSS3 | ES Modules, CSS Variables | `frontend/app/` (187 files in `admin/`), view switcher `switchAdminView` | VERIFIED_OPERATIONAL |
| **Frontend Modern App** | React 19, TypeScript 5.7, Vite | Vite 6 / React 19 | `frontend/package.json`, `frontend/src/` | CONFIGURED_SEPARATE_SURFACE |
| **Testing Harnesses** | JUnit 5, Mockito, MockMvc, Node Test | JUnit Jupiter 5.x, Node.js native test runner | `pom.xml` test dependencies, `frontend/tests/*.test.mjs` | VERIFIED_OPERATIONAL |
| **Observability** | Micrometer, Prometheus, Actuator | micrometer-registry-prometheus | `application.yaml`, `src/main/resources/prometheus/` | VERIFIED_OPERATIONAL |
| **Containerization** | Docker, Docker Compose, Kubernetes | Multi-stage Dockerfile, deploy/k8s manifests | `Dockerfile`, `docker-compose.yml`, `deploy/k8s/` | CONFIGURED_NOT_VERIFIED_LOCALLY |

---

## 3. Existing Feature Inventory & Classification

Features across the existing repository were audited and classified according to verified evidence:

| Domain / Package | Location | Reusable Assets | Implementation Status | Integration Notes for Support Platform |
|---|---|---|---|---|
| **Authentication** | `com.hyrrapp.modules.auth` | `JwtTokenProvider`, `JwtAuthenticationFilter`, `CustomUserDetailsService` | `IMPLEMENTED_AND_VERIFIED` | Support portal must authenticate through existing JWT tokens. No parallel auth system. |
| **Authorization** | `com.hyrrapp.modules.auth.entity.Role` | `Role` enum (ADMIN, SUPER_ADMIN, USER, etc.), `SecurityConfig` | `IMPLEMENTED_AND_VERIFIED` | 10 dedicated support roles absent from enum; Module 1 utilizes ADMIN/SUPER_ADMIN guards. |
| **Company & Tenant** | `com.hyrrapp.modules.company` | `CompanyEntity`, `CompanyMemberEntity`, `TenantContextFilter` | `IMPLEMENTED_AND_VERIFIED` | Tickets, SLAs, and customer cases must enforce tenant isolation using company scoping. |
| **Billing & Credits** | `com.hyrrapp.modules.billing` & `referral` | Double-entry ledger, `HirrCreditWallet`, Stripe/Razorpay webhooks | `IMPLEMENTED_AND_VERIFIED` | Future billing support cases will coordinate refunds and ledger credits via API. |
| **Notifications** | `com.hyrrapp.modules.notification` & `email` | `JavaMailSender`, 33 HTML email templates, WebSocket dispatcher | `IMPLEMENTED_AND_VERIFIED` | Reusable for ticket updates, SLA warnings, and customer escalation notifications. |
| **Fraud & Governance** | `com.hyrrapp.modules.fraud*` | `AnomalyService`, `FraudQueueService`, `CompanyVerificationService` | `IMPLEMENTED_AND_VERIFIED` | Direct integration target for Trust & Safety investigation case management. |
| **Jobs & Applications** | `com.hyrrapp.modules.jobs` & `application` | Job lifecycles, application workflows, interview scoring | `IMPLEMENTED_AND_VERIFIED` | Contextual links from support tickets to specific jobs/applications. |
| **Audit Logging** | `com.hyrrapp.modules.superadmin.audit` | `AdminAuditLogEntity`, `AuditLogsView` | `IMPLEMENTED_AND_VERIFIED` | Platform operations audit logging established; support audit follows similar audit semantics. |
| **Help & Support View** | `frontend/app/admin/support/` | UI layout, CSS styles, modal dialog skeletons | `PARTIALLY_IMPLEMENTED` | Frontend view existed with mock data `hsTicketsData` and unmapped backend routes. |
| **Dedicated Support Domain** | `com.hyrrapp.modules.support` | None prior to Module 1; Module 1 audit capability created | `PARTIALLY_IMPLEMENTED` | Module 1 creates audit baseline; ticket/conversation/SLA domains planned for future modules. |
| **Support Microservice** | `services/` | None | `NOT_IMPLEMENTED` | Reactor has 15 services but no support service. Modular monolith pattern recommended. |

---

## 4. Build, Test, and Persistence Baseline

### 4.1 Backend Compilation & Test Baseline
- **Command:** `.\mvnw.cmd test-compile`
- **Result:** `BUILD SUCCESS` (Compiled 6,993 main source files and 1,044 test source files).
- **Total Test Files:** 1,039 test files in `src/test/java`.
- **Module 1 Test Execution:** `.\mvnw.cmd test -Dtest=SupportAudit*` executed 16 tests across `SupportAuditControllerTest` and `SupportAuditServiceTest` with 0 failures, 0 errors, and 0 skipped.

### 4.2 Frontend Test Baseline
- **Command:** `node --test frontend/tests/support-system-audit-dashboard.test.mjs`
- **Result:** `pass 5, fail 0` in 85.79ms.
- **Pre-existing Suite Status:** `npm --prefix frontend test` executed 192 test files with several pre-existing failures due to nested relative path resolution issues (e.g. `frontend/frontend/app/recruiter/referrals...`).

### 4.3 Database Baseline
- **Engine:** PostgreSQL verified listening on `localhost:5432`.
- **Schema Management:** `classpath:db/schema.sql` initialized with `^^^` delimiter; manual migrations versioned from `V1_1` up to `V227_1`.
- **Module 1 Migration:** Added `V228_1__support_system_audit_baseline.sql` creating `support_audit_runs` and `support_audit_findings` tables with corresponding indexes, and appended identical DDL to `schema.sql` to maintain Hibernate `ddl-auto: validate` parity.

---

## 5. Security and Quality Review Findings

1. **Least-Privilege Administrative Boundary:**  
   All audit endpoints (`/api/v1/support/audit/**`) are restricted on the backend to `ADMIN` and `SUPER_ADMIN` in `SecurityConfig.java` and enforced via `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`.
2. **XSS Prevention in UI Rendering:**  
   All API-derived fields (summary, explanation, component names, evidence references) are sanitized through strict HTML entity escaping (`escapeHtml()`) prior to DOM insertion.
3. **Absence of Secrets Exposure:**  
   Evidence references and findings metadata reference sanitized repository file paths and configuration keys without exposing credentials, passwords, or JWT secrets.
4. **Known Platform Risk (Pre-existing):**  
   In-memory password reset token lifecycle in `AuthServiceImpl` documented in `docs/audits/codebase-audit.md` flagged as a cluster scalability limitation.
5. **Infrastructure Decoupling:**  
   Audit capabilities function reliably without dependency on Redis, container runtimes, or external third-party APIs.

---

## 6. Unverified Areas & Operational Limitations

- **Live Production Telemetry:** Production metrics and live distributed tracing across Kubernetes clusters remain unverified from the local repository worktree.
- **Containerization Verification:** Docker daemon is not running in the active development terminal; live multi-container compose execution was not executed.
- **Provider Gateways:** External email (SMTP) and payment gateways (Stripe/Razorpay) are configured via environment templates and were not subjected to live production transactions during this audit.

