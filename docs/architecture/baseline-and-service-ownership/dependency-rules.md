# Architectural Dependency Rules & Service Boundary Governance

## 1. Overview & Purpose

This document establishes the canonical **architectural dependency rules, build boundaries, and runtime guardrails** for the HirrApp microservices migration program. 

These rules prevent architectural erosion, circular dependencies, cross-service leakage, unauthenticated internal route exposure, and shared-database concurrency corruption.

---

## 2. Core Architectural Rules

### Rule 1: Gateway Statelessness & Persistence Isolation
* **Description**: The Edge API Gateway (`hyrrapp-gateway`) operates strictly as an ingress reverse-proxy, header sanitization filter, and dynamic route dispatcher.
* **Invariant**: The Gateway must **NEVER** contain direct persistence dependencies, Spring Data repositories (`Repository`, `JpaRepository`), or JPA `@Entity` classes.
* **Enforcement**: Automated in `ServiceBoundaryGuardrailTest#testGatewayStatelessnessAndZeroRepositories`.

### Rule 2: Inter-Service Package Decoupling
* **Description**: Autonomous microservices must never import implementation packages belonging to other microservices.
* **Invariants**:
  - `hyrrapp-billing-service` contains **zero** imports of `com.hyrrapp.notification` or `com.hyrrapp.gateway`.
  - `hyrrapp-notification-service` contains **zero** imports of `com.hyrrapp.billing` or `com.hyrrapp.gateway`.
  - `hyrrapp-gateway` contains **zero** imports of `com.hyrrapp.billing` or `com.hyrrapp.notification`.
  - Shared technical contracts reside strictly in `hyrrapp-common` (`com.hyrrapp.common.*`).
* **Enforcement**: Automated in `ServiceBoundaryGuardrailTest#testNoCrossServiceImportsInExtractedServices`.

### Rule 3: Single-Writer Database Ownership
* **Description**: Every table in the system has exactly **one canonical domain owner** responsible for mutations. Direct cross-domain SQL writes are strictly prohibited.
* **Invariants**:
  - `notification_events` and `webhook_deliveries` are owned exclusively by `hyrrapp-notification-service`.
  - `billing_plans`, `company_subscriptions`, `billing_invoices`, and `payment_records` are owned exclusively by `hyrrapp-billing-service`.
  - Core recruitment tables (`users`, `companies`, `job_postings`, `job_applications`, `interviews`) are owned by their respective modules in the Core Monolith until extracted.
  - Cross-domain data queries and mutations must flow through explicit REST APIs or event contracts.
* **Enforcement**: Automated in `DatabaseOwnershipAndMigrationTest` and `ServiceBoundaryGuardrailTest#testSchemaOwnershipInvariants`.

### Rule 4: Internal Endpoint Isolation & Ingress Blocking
* **Description**: Private service-to-service endpoints live exclusively under the `/internal/**` path hierarchy.
* **Invariants**:
  - Ingress Gateway unconditionally blocks public requests targeting `/internal/**` with HTTP 403 `GATEWAY_FORBIDDEN`.
  - Direct access to `/internal/**` requires internal service authentication via `InternalServiceSecurityFilter`.
* **Enforcement**: Automated in `GatewayServiceIntegrationTest` and `ApiGatewayArchitectureAndRoutingTest`.

### Rule 5: Cryptographic HMAC-SHA256 Request Signing & Replay Protection
* **Description**: Inter-service communication uses time-bound HMAC-SHA256 signatures (`InternalHmacSigner`) rather than raw static shared secrets.
* **Invariants**:
  - Canonical payload format: `callerService:timestampMs:HTTP_METHOD:requestPath`.
  - Request headers: `X-Caller-Service`, `X-Internal-Timestamp`, `X-Internal-Signature`.
  - Maximum allowed clock skew: **300,000 ms (5 minutes)**. Requests outside this window are rejected to prevent replay attacks.
  - Constant-time verification: `MessageDigest.isEqual` is enforced to prevent side-channel timing attacks.
  - Backward compatibility: Legacy callers sending `X-Internal-Service-Key` are authenticated via constant-time byte comparison during the transition phase.
* **Enforcement**: Automated in `ServiceBoundaryGuardrailTest#testHmacSignerDeterministicSignatureAndReplayDefense` and `InternalServiceCommunicationTest`.

### Rule 6: Host Database Safety & Port Isolation
* **Description**: Automated tests and test containers must never target the developer's normal local database on host port 5432 (`HyrrApp`).
* **Invariants**:
  - `PostgresTestEnvironment.isUnsafeHostDatabase()` strictly blocks connection strings referencing port 5432 or database name `hyrrapp`.
  - Isolated test containers run on port 5433 or ephemeral dynamic ports.
* **Enforcement**: Automated in `PostgresTestEnvironmentSafetyTest` (7 tests, 0 skips).

---

## 3. Architecture Guardrails Verification Matrix

| Guardrail ID | Target Boundary | Checked In Suite | Verification Mechanism | Status |
|:---|:---|:---|:---|:---|
| **GR-01** | Gateway Statelessness | `ServiceBoundaryGuardrailTest` | Source AST & Classpath Inspection | **PASS** |
| **GR-02** | Cross-Service Imports | `ServiceBoundaryGuardrailTest` | Source AST Import Validation | **PASS** |
| **GR-03** | Internal HMAC Signing | `ServiceBoundaryGuardrailTest` | Cryptographic RFC 2104 SHA-256 Vector Tests | **PASS** |
| **GR-04** | 5-Minute Replay Defense | `ServiceBoundaryGuardrailTest` | Timestamp Skew Boundary Checks | **PASS** |
| **GR-05** | Single-Writer Persistence | `DatabaseOwnershipAndMigrationTest` | Ownership Registry & Permission Validation | **PASS** |
| **GR-06** | Developer DB Protection | `PostgresTestEnvironmentSafetyTest` | Fail-Closed Host Safety Gate Filter | **PASS** |
| **GR-07** | Migration Monotonicity | `DatabaseMigrationGovernanceTest` | V{major}_{minor} Monotonic Sequence Check | **PASS** |
