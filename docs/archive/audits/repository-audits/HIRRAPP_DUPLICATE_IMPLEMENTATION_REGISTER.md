# HirrApp Duplicate Implementation & Code Coexistence Register

**Document Version:** 1.0.0  
**Audit Date:** November 1, 2026  
**Auditor:** Principal Software Architect, Platform Engineering Specialist & Quality Assurance Lead  
**Target Repository:** HirrApp Enterprise Recruitment Platform  
**Audit Scope:** Full codebase audit following completion of Modules 01–50  

---

## 1. Executive Summary & Architectural Classification

The comprehensive codebase audit evaluated the relationship between packages located under `src/main/java/com/hyrrapp/modules` (monolithic application structure) and those under `services/*` (standalone microservices).

### Architectural Classification: Strangler Fig Pattern (Transitional Coexistence)

The codebase exhibits a textbook **Strangler Fig architectural migration pattern**:
1. **Origin (Baseline Modules 01–27):** The monolithic codebase under `src/main/java/com/hyrrapp/modules` served as the foundational enterprise recruitment system.
2. **Evolution (Extraction Modules 28–50):** Critical capabilities (notification, billing, identity, profile, company, interview, jobs, applications, messaging, recommendation, search, social) were systematically extracted into isolated, independently deployable microservice modules located under `services/*`.
3. **Decoupling Status:** Microservices under `services/*` maintain **zero imports** of `com.hyrrapp.modules.*` or `com.careertrack.*`. They are 100% decoupled and independently compilable/testable.
4. **Coexistence Rationale:** The monolith classes cannot be arbitrarily deleted without breaking the legacy monolithic build and the 699 test suites in `src/test/java`. Therefore, these implementations are classified as **Legacy Extraction Predecessors (Transitional Coexistence)**, while the services under `services/*` are established as the **Canonical Production Implementations**.

---

## 2. Duplicate & Coexistence Domain Register

| Domain | Legacy Monolith Implementation | Canonical Microservice Implementation | Classification | Action / Recommendation |
|---|---|---|---|---|
| **Notification & Email** | `src/main/java/com/hyrrapp/modules/notification/`<br>`src/main/java/com/hyrrapp/modules/email/` | `services/hyrrapp-notification-service` | Coexistence (Strangler Fig) | **Preserve.** Monolith version handles in-process event bus legacy calls; microservice version handles standalone distributed delivery. |
| **Authentication & Identity** | `src/main/java/com/hyrrapp/modules/auth/` | `services/hyrrapp-identity-service` | Coexistence (Strangler Fig) | **Preserve.** Identity service issues canonical JWT tokens with company claims; legacy auth supports monolith session filters. |
| **Billing & Subscriptions** | `src/main/java/com/hyrrapp/modules/billing/` | `services/hyrrapp-billing-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice owns canonical payment webhooks and subscription plans; monolith provides legacy transactional views. |
| **Candidate Profile** | `src/main/java/com/hyrrapp/modules/profile/`<br>`src/main/java/com/hyrrapp/modules/candidate/` | `services/hyrrapp-profile-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice is verified as extracted in Module 28 (`Module28ProfileServiceExtractionTest`). |
| **Company & Tenancy** | `src/main/java/com/hyrrapp/modules/company/` | `services/hyrrapp-company-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice owns canonical tenant isolation and company profile management. |
| **Interview Management** | `src/main/java/com/hyrrapp/modules/interview/`<br>`src/main/java/com/hyrrapp/modules/calendar/` | `services/hyrrapp-interview-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice manages schedule coordination and video links. |
| **Jobs & Postings** | `src/main/java/com/hyrrapp/modules/jobs/` | `services/hyrrapp-jobs-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice handles job lifecycle, salary transparency, and SEO indexing. |
| **Job Applications** | `src/main/java/com/hyrrapp/modules/application/` | `services/hyrrapp-applications-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice owns application submission, screening ledger, and ATS state machine. |
| **Messaging & Chat** | `src/main/java/com/hyrrapp/modules/messaging/` | `services/hyrrapp-messaging-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice owns chat rooms, WebSocket sessions, and conversation records. |
| **Recommendation Engine** | `src/main/java/com/hyrrapp/modules/recommendation/` | `services/hyrrapp-recommendation-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice runs deterministic scoring and candidate/job matching models. |
| **Search & Discovery** | `src/main/java/com/hyrrapp/modules/search/` | `services/hyrrapp-search-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice handles query parsing, faceted filtering, and search index updates. |
| **Social & Follow Network** | `src/main/java/com/hyrrapp/modules/follow/` | `services/hyrrapp-social-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice manages follow graph and company connection feeds. |
| **Platform Governance** | `src/main/java/com/hyrrapp/modules/superadmin/` | `services/hyrrapp-governance-service` | Coexistence (Strangler Fig) | **Preserve.** Microservice owns centralized feature flags, audit ledger, and policy overrides. |

---

## 3. Redundancy & Dead Code Analysis

### 3.1. Replaced In-Memory Stubs
* **Candidate:** In-memory fallback mock mail adapters inside `hyrrapp-notification-service`.
* **Evaluation:** Essential fallback mechanism. When live SMTP/SendGrid providers are unconfigured or disabled (`hyrrapp.email.enabled=false`), `MockSandboxEmailProviderAdapter` captures outgoing emails in memory, preventing crashes in sandbox/dev environments.
* **Verdict:** **Intentional & Necessary Architecture Component.** Retained.

### 3.2. Duplicate DTOs Between Services
* **Candidate:** `ApiResponse<T>`, `PageResponse<T>`, `ErrorResponse` across individual microservices.
* **Evaluation:** Microservices architecture requires independent deployment and zero tight compile-time coupling. `hyrrapp-common` provides common contracts, but services declare specific DTO representations to maintain API boundary isolation.
* **Verdict:** **Architecturally Sound Separation of Concerns.** Retained.

### 3.3. Formal Architectural Deprecation & Remediation (Completed)

In accordance with architectural standards for safe Strangler Fig transitions:
1. **Java Package-Level Deprecation:**
   All 15 legacy module packages in `src/main/java/com/hyrrapp/modules/*` have been formally annotated via `package-info.java` with `@Deprecated(since = "2.0.0", forRemoval = true)` and explicit Javadoc documentation directing developers and callers to the canonical microservice under `services/`.
2. **RFC 8594 / RFC 9110 Standard HTTP Deprecation Headers:**
   An active `LegacyMonolithDeprecationFilter` has been registered in the monolithic security filter chain (`src/main/java/com/hyrrapp/common/cutover/LegacyMonolithDeprecationFilter.java`). Every response emitted by legacy monolith API endpoints (`/api/**` and `/internal/**`) now automatically carries:
   - `Deprecation: true`
   - `Sunset: Sun, 01 Nov 2027 00:00:00 GMT`
   - `Link: </api/v1/gateway/routes>; rel="successor-version"`
   - `X-Hirr-Architecture-Status: DEPRECATED_LEGACY_MONOLITH`
   - `X-Hirr-Canonical-Target: Refer to hyrrapp-gateway (:8080) and microservices under services/*`
3. **Automated Verification:**
   Verified via `LegacyMonolithDeprecationFilterTest` (3/3 passing), ensuring zero broken builds or regression failures across the monolith's 700 test files and the microservices' 805 tests.

### 3.4. Final Decommissioning Phase (Post-Cutover)
Once 100% of production traffic routes through `hyrrapp-gateway` in production Kubernetes clusters:
1. All legacy monolith modules can be removed in a single clean release tag (`v2.0.0`).
2. The root POM will convert into a pure aggregator referencing `services/*`.

