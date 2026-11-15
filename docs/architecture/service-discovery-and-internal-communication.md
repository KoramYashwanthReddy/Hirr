# HirrApp Enterprise Support System — Service Discovery, Registration & Internal Service Communication

## 1. Executive Summary
- **Module:** Module 8 of 120
- **Phase:** Phase 2 — Microservices Foundation & Infrastructure
- **Exact Module Name:** Service Discovery, Registration & Internal Service Communication
- **Discovery Strategy:** Hybrid In-Process Interface Contracts & Direct Externalized Configuration (`DIRECT_CONFIG_AND_IN_PROCESS`).
- **Baseline Architecture:** Modular Monolith (`MODULAR_MONOLITH`) transitioning to selective independent microservices.
- **Technology Stack:** Java 21, Spring Boot 4.1.1, Spring Security JWT, PostgreSQL, Redis, Vanilla JS / HTML5 / CSS3.

This architecture specification formalizes the service discovery strategy, internal service addressing conventions, service-to-service authentication mechanisms, connection/read timeouts, failure handling, and tenant isolation rules for the HirrApp Enterprise Support System. Grounded in ADR-0001 (Modular Monolith Deployment Baseline), it establishes a secure and observable internal communication model without introducing unnecessary service registry infrastructure.

---

## 2. Discovery Strategy & Architectural Decision

### 2.1 Evaluated Discovery Options
1. **Option A — Direct Configuration [APPROVED FOR CANDIDATE SERVICES]:**
   - Configured base URLs via environment variables (`${HYRRAPP_ENDPOINT_TRUST_SAFETY}`, `${HYRRAPP_ENDPOINT_SUPPORT_AI}`).
   - *Rationale:* Candidate microservices are fixed in count and have well-defined operational environments. Direct configuration avoids clustering overhead and single-point-of-failure vulnerabilities.
2. **Option B — Platform-Provided Discovery (DNS / Container Orchestration) [APPROVED PRODUCTION ALIGNMENT]:**
   - Internal DNS names (e.g. `trustsafety.internal.hyrrapp.com`) resolved transparently by container/Kubernetes networking.
3. **Option C — Dedicated Service Registry (Netflix Eureka / HashiCorp Consul) [REJECTED]:**
   - *Rationale:* Introducing Eureka or Consul for a system where core services reside within a modular monolith adds needless operational overhead, network latency, and infrastructure failure modes. In accordance with rule 5, this option is strictly rejected.
4. **Option D — Modular-Monolith In-Process Interfaces [APPROVED FOR CORE SERVICES]:**
   - *Rationale:* Core platform services (`SVC-AUTH-IDENTITY`, `SVC-COMPANY-ORG`, `SVC-BILLING-FINANCE`) and core support modules (`SVC-SUPPORT-CORE`) communicate in-process via compiled Java interfaces and DTO contracts. Zero network latency and zero serialization overhead.

### 2.2 Selected Architecture
A hybrid approach (`DIRECT_CONFIG_AND_IN_PROCESS`):
- **In-Process Interface Contracts:** For all monolith-hosted domain modules (`com.hyrrapp.modules.support.*` and platform authorities).
- **Direct Externalized Configuration:** For candidate physically isolated microservices (`SVC-TRUST-SAFETY` and `SVC-SUPPORT-AI`).

---

## 3. Service Identity & Addressing Conventions

1. **Logical Service Identities:** Services are identified by stable, uppercase alphanumeric tokens (`SVC-SUPPORT-CORE`, `SVC-TRUST-SAFETY`, `SVC-SUPPORT-AI`, `SVC-AUTH-IDENTITY`, `SVC-COMPANY-ORG`, `SVC-BILLING-FINANCE`), never by transient network IP addresses or hostnames.
2. **SSRF & URL Resolution Safety:**
   - The `InternalServiceEndpointResolver` resolves endpoints strictly from the verified service catalog.
   - Unknown service IDs return an empty optional (`Optional.empty()`), preventing arbitrary URL construction or Server-Side Request Forgery (SSRF) attacks.

---

## 4. Internal Communication Standards

### 4.1 Timeouts & Performance SLAs
- **Connection Timeout:** Pinned to `3000 ms` (`HYRRAPP_SERVICES_CONNECT_TIMEOUT_MS`).
- **Read Timeout:** Pinned to `5000 ms` (`HYRRAPP_SERVICES_READ_TIMEOUT_MS`), with an extended `8000 ms` window for AI copilot inference payloads (`REL-AI-TO-SUPPORT`).
- **No Indefinite Waiting:** All client invocations enforce strict timeouts; unbounded blocking is prohibited.

### 4.2 Retry Policy & Financial Protection
- **Read-Only / Idempotent Calls:** Bounded retries permitted (max 2 attempts with exponential backoff).
- **Financial & Mutation Calls:** Automatic transport retries are **strictly forbidden** for financial ledger adjustments (`REL-SUPPORT-TO-BILLING`) to prevent duplicate refund concessions or invoice credits.
- **Escalation Invocations:** Must supply an immutable `Idempotency-Key` header before any retry attempt is executed.

---

## 5. Service-to-Service Authentication & Tenant Isolation

1. **Internal Service Authentication:**
   - External HTTP communication to candidate microservices requires an internal service key passed in `X-Internal-Service-Key` or signed service JWTs.
   - The key is injected via `HYRRAPP_INTERNAL_SERVICE_KEY` and never hardcoded in source files.
2. **Tenant Context Propagation:**
   - Tenant boundaries (`company_id`) are resolved from the authenticated caller's `SecurityContextHolder` or cryptographically verified JWT claims.
   - Cross-service calls cannot accept tenant context solely from unverified caller HTTP headers.
3. **Privilege Segregation:**
   - General support agents cannot view Trust & Safety tickets or query `SVC-TRUST-SAFETY` directly (enforcing ADR-0005).

---

## 6. Frontend Dashboard: Service Discovery & Communication Center

The **HirrApp Service Discovery & Communication Center** is deployed in [frontend/app/admin/service-discovery/](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/admin/service-discovery/):
- **Overview KPIs:** Real-time metrics for total cataloged services (8), in-process modules (6), direct config endpoints (2), active relationships (5), and discovery strategy.
- **Service Inventory:** Searchable and filterable table (by Discovery Strategy) with a slide-in service detail drawer.
- **Communication Explorer:** Table mapping source, target, purpose, communication type, authentication requirements, timeouts, and tenant scopes.
- **Endpoint Resolution & Clients:** Technical specifications for timeouts, SSRF prevention, and internal service key authentication.
- **Diagnostics & Health:** Live verification table reporting reachability, latency (0ms in-process), and authentication status.
- **Validation Panel:** Live verification report asserting 0 unknown services, 0 unauthenticated relationships, and 0 arbitrary URL vulnerabilities.

