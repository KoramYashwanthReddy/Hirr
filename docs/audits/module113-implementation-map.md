# HirrApp Module 113 — API and Event Contract Testing & Backward Compatibility Verification
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Implementation Matrix

| Area | Existing State | Evidence | Verified Gap | Required Action |
| :--- | :--- | :--- | :--- | :--- |
| **API Contract Inventory** | Preliminary contract inventory exists from Module 11. | `src/main/resources/architecture/api-contract-inventory.json` | Lacks in-app runtime registry and differential compatibility engine. | Implement `support_api_contracts` table and dynamic schema analyzer (`INV-CONTRACT-01`). |
| **Event Contract Inventory** | Preliminary event catalog exists from Module 12. | `src/main/resources/architecture/event-contract-inventory.json` | Event contracts not tracked with runtime schema enforcement or idempotency keys. | Implement `support_event_contracts` with mandatory idempotency key governance (`INV-CONTRACT-05`). |
| **Provider Verification** | Controller endpoints tested using isolated Spring MVC mock tests. | `src/test/java/com/hyrrapp/modules/*` | No automated provider contract verification engine validating response shapes. | Implement deterministic contract verification runner in `SupportContractGovernanceService` (`INV-CONTRACT-03`). |
| **Consumer Expectation** | Frontend and client assumptions are implicit in DTOs. | `frontend/app/*` | Consumers cannot register exact expectation contracts or verify against providers. | Support consumer expectation contracts and baseline comparison (`INV-CONTRACT-04`). |
| **Backward Compatibility** | Manual review during PR cycles. | Git history / PR notes | No algorithmic schema delta engine to catch breaking changes (e.g., removed fields, type shifts). | Build schema differential engine categorizing `COMPATIBLE`, `BREAKING_CHANGE`, `REVIEW_REQUIRED`, `INSUFFICIENT_EVIDENCE` (`INV-CONTRACT-02`). |
| **Security & Multi-Tenancy** | Spring Security `@PreAuthorize` and `X-Tenant-Id` headers. | `SupportSecurityEvaluator.java`, `SecurityConfig.java` | Contract definitions do not explicitly validate required roles and tenant isolation. | Validate security and tenant isolation contract definitions (`INV-CONTRACT-06`) and enforce Auditor Guard (`INV-CONTRACT-07`). |
| **CI/CD Quality Gates** | Module 111 pipeline runs test and security scanning. | `.github/workflows/ci-cd.yml`, Module 111 service | Deployment pipelines lack an automated contract compatibility gate. | Integrate contract verification into delivery pipeline quality gates (`INV-CONTRACT-08`). |
| **Operational Visibility** | Static catalogs in resources directory. | `src/main/resources/architecture/*` | SREs and platform engineers lack a live console to inspect contracts, baselines, and runs. | Build SRE Contract Governance Console in `frontend/app/support-contracts/` (`INV-CONTRACT-01`). |

---

### 2. Architecture Classification & Infrastructure Reality

#### A. Modular Monolith Architecture
HirrApp is classified as a **Modular Monolith**:
- Single Spring Boot application on Java 21 LTS compiling to `target/hyrrapp.jar`.
- Embedded static frontend assets (`frontend/`) packaged directly inside `target/classes/static`.
- In-process domain event bus backed by Spring `ApplicationEventPublisher` and `@TransactionalEventListener`.
- **No External Broker Requirement**: Contract verification and compatibility analysis execute deterministically in-process using JSON Schema and OpenAPI diffing without external Pact brokers or Kafka clusters.

#### B. Compatibility Classification Taxonomy
The differential analyzer categorizes schema changes into four explicit states:
1. `COMPATIBLE`:
   - Adding optional request fields.
   - Adding response fields.
   - Adding new enum values.
   - Adding new endpoint paths or HTTP methods.
2. `BREAKING_CHANGE`:
   - Removing existing request or response fields.
   - Changing field types (e.g. `string` -> `integer`).
   - Adding mandatory request fields.
   - Removing enum values.
   - Removing endpoint paths or HTTP methods.
3. `REVIEW_REQUIRED`:
   - Relaxing or altering complex regular expression patterns.
   - Modifying pagination default page sizes or boundary limits.
   - Deprecating endpoints with active traffic.
4. `INSUFFICIENT_EVIDENCE`:
   - Schema baseline unavailable or contract definition malformed.
   - Schema comparison cannot establish formal provenance.

---

### 3. Invariants & Security Boundaries

1. `INV-CONTRACT-01` (**Authoritative Contract Specification Truth**): All APIs and events must be formally specified with valid JSON / OpenAPI schemas.
2. `INV-CONTRACT-02` (**Zero Breaking Changes Without Deprecation Window**): Breaking changes are blocked automatically unless a formal version deprecation lifecycle is approved.
3. `INV-CONTRACT-03` (**Deterministic Provider Contract Verification**): Contract verification runs deterministically in CI/CD without external broker dependencies.
4. `INV-CONTRACT-04` (**Consumer Expectation Preservation**): Provider changes must be validated against registered consumer expectations.
5. `INV-CONTRACT-05` (**Event Schema Evolution & Idempotency**): Event contracts must declare `idempotencyKey` and maintain backward compatibility.
6. `INV-CONTRACT-06` (**Security & Tenant Isolation Contract Guarantee**): Required roles and tenant isolation headers (`X-Tenant-Id`) are strictly enforced and verified.
7. `INV-CONTRACT-07` (**Auditor Zero-Mutation Guard**): Auditor roles are strictly read-only; mutation endpoints reject auditor requests.
8. `INV-CONTRACT-08` (**Mandatory CI/CD Contract Quality Gates**): Compatibility verification is enforced as a required quality gate before promotion.

---

### 4. Implementation Deliverables

1. Database schema migration: `V295_27__api_event_contract_testing_compatibility.sql`.
2. Domain entities & JPA repositories:
   - `SupportApiContractEntity` / `SupportApiContractRepository`
   - `SupportEventContractEntity` / `SupportEventContractRepository`
   - `SupportContractVerificationEntity` / `SupportContractVerificationRepository`
   - `SupportContractBaselineEntity` / `SupportContractBaselineRepository`
3. Core service layer & DTOs:
   - `SupportContractGovernanceService` / `SupportContractGovernanceServiceImpl`
   - Schema differential engine with breaking-change detection.
4. Security evaluator additions & URL patterns:
   - Evaluator methods in `SupportSecurityEvaluator.java`.
   - Security matcher in `SecurityConfig.java`.
5. REST Controller:
   - `SupportContractGovernanceController.java` (`/api/v1/support/contract-governance/**`).
6. SRE Frontend Console:
   - `frontend/app/support-contracts/` (`index.html`, `contracts.html`, `contracts.css`, `contracts.api.js`, `contracts.js`).
7. Acceptance & Unit Test Suites:
   - Node acceptance suite (`frontend/tests/module113-contract.test.mjs` - 35 criteria AC-01 to AC-35 across 7 suites).
   - JUnit 5 test suite (`src/test/java/com/hyrrapp/common/contract/Module113ContractGovernanceTest.java` - 10 tests).

