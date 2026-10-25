# Architecture Decision Records (ADRs) — Module 01

## ADR-01: Dual-Reactor Maven Build Strategy and Preservation of the 40-Module Roadmap

### Context
HirrApp contains an existing modular Spring Boot monolith (`pom.xml`) with 557 test classes and a rich candidate/recruitment platform implementation, alongside an extracted services reactor under `services/pom.xml` (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`). 
A historical 40-module migration roadmap governs the domain migration, while this 12-module maturity execution plan establishes engineering readiness. Converting the root into a premature multi-module reactor would break existing monolithic packaging (`hyrrapp.jar`), CI workflows, and deployments.

### Decision
Preserve the root `pom.xml` as an independently buildable, standalone Spring Boot application, and maintain `services/pom.xml` as an autonomous multi-module aggregator for extracted services. Do not force an all-in-one Maven rewrite. Align the 12 maturity steps with the 40-module roadmap without invalidating either plan.

### Alternatives Considered
1. *Merge all services back into the monolith*: Rejects prior extraction progress and loses independently deployable microservices.
2. *Split every package into 40 Maven modules immediately*: High risk of dependency tangles, build bloat, and broken CI.

### Consequences
- **Positive**: Zero regression in root application builds, standalone Docker container packaging, and established CI workflows.
- **Negative**: Requires maintaining two Maven build commands (`mvn test` at root and `mvn -f services/pom.xml test` for services) until Module 02 establishes unified CI orchestration.

### Verification Method
- Root build verification: `./mvnw test -Dtest=BuildArchitectureBaselineTest` (PASS: 3/3).
- Services aggregator verification: `./mvnw -f services/pom.xml test` (PASS: 25/25).

---

## ADR-02: Cryptographic HMAC-SHA256 Inter-Service Authentication with Replay Defense

### Context
Prior architecture reviews identified that inter-service communication relied on a static shared secret (`X-Internal-Service-Key`). While `services/hyrrapp-common` implemented cryptographic HMAC-SHA256 signing, the core backend monolith still relied on naive, non-constant-time string comparison (`!internalKeyHeader.equals(expectedKey)`), which exposed timing attack vulnerabilities and lacked replay protection.

### Decision
Implement `InternalHmacSigner` in the core monolith (`src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java`) and update `InternalServiceSecurityFilter` and `InternalServiceRequestInterceptor`.
1. Primary Authentication: Compute and verify HMAC-SHA256 signatures over canonical payload `caller:timestampMs:method:path` using `X-Internal-Timestamp` and `X-Internal-Signature`.
2. Replay Attack Prevention: Enforce a strict 5-minute skew window (`MAX_ALLOWED_SKEW_MS = 300,000 ms`).
3. Timing Attack Mitigation: Enforce `MessageDigest.isEqual` for constant-time byte comparison.
4. Backward Compatibility: Accept `X-Internal-Service-Key` with constant-time byte matching for legacy internal callers.

### Alternatives Considered
1. *Require mutual TLS (mTLS) immediately*: Exceeds Module 01 scope and requires external certificate infrastructure not yet provisioned.
2. *Leave static shared secret untouched*: Leaves critical security disparity between extracted services and monolithic core.

### Consequences
- **Positive**: Symmetric cryptographic security, replay protection, and constant-time verification across both core and extracted services with 100% backward compatibility.
- **Negative**: Requires synchronized clocks across distributed hosts (tolerates up to 5 minutes skew).

### Verification Method
- Automated tests in `ServiceBoundaryGuardrailTest#testHmacSignerDeterministicSignatureAndReplayDefense` (PASS).
- Core security suite: `InternalServiceCommunicationTest` (PASS: 11/11).

---

## ADR-03: Transitional Single-Writer Database Ownership Prior to Physical Separation

### Context
`docker-compose.microservices.yml` configures the core backend, billing service, and notification service to connect to a single PostgreSQL database (`hyrrapp_services` on port 5433). Attempting immediate physical database separation (database-per-service) in Module 01 would break existing Docker Compose orchestration and data sharing before Step 3.

### Decision
Establish explicit, verifiable **single-writer table ownership boundaries** in Module 01:
- `hyrrapp-notification-service` is the exclusive writer for `notification_events` and `webhook_deliveries`.
- `hyrrapp-billing-service` is the exclusive writer for `billing_plans`, `company_subscriptions`, `billing_invoices`, and `payment_records`.
- `hyrrapp` (Core Platform Kernel) is the exclusive writer for `users`, `companies`, `job_postings`, `job_applications`, and `interviews`.
- Full physical database separation (`billing_db`, `notification_db`, `core_db`) will be executed incrementally in Step 3.

### Alternatives Considered
1. *Immediate big-bang database separation*: Extreme risk of data corruption, broken foreign keys, and migration failures in Module 01.
2. *Unrestricted shared table access*: Breaches microservice autonomy and causes distributed schema deadlocks.

### Consequences
- **Positive**: Enforces bounded context boundaries in code and tests while keeping runtime deployments functional and stable.
- **Negative**: Requires operational discipline until physical database schemas and independent users are provisioned in Step 3.

### Verification Method
- Automated test: `DatabaseOwnershipAndMigrationTest` (PASS: 10/10).
- Guardrail test: `ServiceBoundaryGuardrailTest#testSchemaOwnershipInvariants` (PASS).

---

## ADR-04: Ingress Gateway Path-Based Dispatching with Strict `/internal/**` Rejection

### Context
The HirrApp Edge Gateway (`hyrrapp-gateway` on port 8080) acts as the single reverse-proxy entry point for external web, mobile, and webhook clients. Internal service endpoints (`/internal/**`) expose administrative and inter-service APIs that must never be accessible to public internet traffic.

### Decision
1. Dynamic Route Dispatching: Route `/api/v1/billing/**` to Billing Service (8083), `/api/v1/notifications/**` to Notification Service (8082), and `/api/**` to Core Backend (8081).
2. Direct Ingress Blocking: Gateway unconditionally rejects incoming requests to `/internal/**` with HTTP 403 `GATEWAY_FORBIDDEN`.
3. Ingress Header Sanitization: Gateway strips untrusted incoming forwarded claims, preventing spoofed `X-Caller-Service` or internal tokens from external clients.

### Alternatives Considered
1. *Rely on network firewall alone*: Violates defense-in-depth principles; gateway must actively reject internal routes.
2. *Expose internal endpoints on different ports*: Increases port management complexity in container environments.

### Consequences
- **Positive**: Zero accidental exposure of internal endpoints to public clients; clean single ingress URL.
- **Negative**: Internal inter-service calls must bypass the edge gateway or use internal service mesh/DNS.

### Verification Method
- Automated test: `GatewayServiceIntegrationTest` (PASS: 6/6).
- Core routing test: `ApiGatewayArchitectureAndRoutingTest` (PASS).
