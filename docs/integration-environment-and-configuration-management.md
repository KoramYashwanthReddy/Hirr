# Module 27 — Integration Environment & Configuration Management

## Architectural Overview

Module 27 delivers an enterprise-grade, secure, multi-tenant Integration Environment & Configuration Management subsystem for HirrApp's Enterprise Integration Platform. Operating directly alongside external provider adapters (Module 17), automation workflows (Module 18), outbound webhook endpoints (Modules 19–21), transactional event bus outbox (Module 22), and health/alert systems (Modules 23–26), Module 27 establishes:

1. **Logical Environment Isolation:** Native multi-tier logical separation supporting `DEVELOPMENT`, `TESTING`, `STAGING`, and `PRODUCTION` tiers per tenant without hardcoding environment identifiers.
2. **Environment-Specific Integration Configurations:** Allows each integration instance (Slack, GitHub, Greenhouse, SMTP Relay, OpenAI, Stripe) to maintain independent, versioned, non-secret configuration parameters per environment.
3. **Rigorous Configuration Validation Engine:** Pre-activation validation workflow inspecting provider adapter schema constraints (`IntegrationAdapter.validateConfiguration`), credential references in vault, environment security policies (e.g. strict HTTPS and non-loopback network addresses in production), and instance lifecycle invariants.
4. **Controlled Configuration Lifecycle:** State machine enforcing `DRAFT` &rarr; `VALIDATING` &rarr; `VALID` &rarr; `ACTIVE` transitions. Invalid or blocked configurations are prevented from entering runtime execution.
5. **Safe Promotion Pipeline:** Governed configuration promotion between tiers (e.g., Development &rarr; Testing &rarr; Staging &rarr; Production) with source validation, pre-flight diff simulation, target override specialization, and mandatory role verification (`SUPER_ADMIN` or `COMPANY_OWNER`) with explicit confirmation for Production deployments.
6. **Credential Segregation:** Strict cryptographic separation of secrets. Raw secrets, tokens, and passwords are never copied between environments or stored in plain configuration columns. Cross-environment credential substitution (e.g. dev secrets in production or prod secrets in development) is blocked by the validation engine.
7. **Environment Comparison & Drift Detection:** Side-by-side configuration diffing between environments with automatic redaction of sensitive parameters.
8. **Rollback & Version Governance:** Safe rollback capability allowing tenants to restore previously validated configurations into a new active version without corrupting runtime state.
9. **Tamper-Evident Audit Logging:** Detailed chronological auditing for all environment updates, validations, activations, promotions, and rollbacks via `IntegrationConfigAuditService`.
10. **Enterprise Web Dashboard:** Responsive single-page interface located at `/app/integrations/environments/` featuring tier switching pills, KPI metrics, JSON schema editing, live diff preview modals, promotion wizards, comparison views, and audit log inspection.

---

## Logical Environment Tiers

The system provides 4 standard default tiers automatically seeded for every active tenant scope, with support for custom environments:

| Environment Tier | Default Key | Order Index | Production Flag | Policy Restrictions |
| :--- | :--- | :--- | :--- | :--- |
| **DEVELOPMENT** | `development` | 10 | `false` | Local developer sandboxes, mock endpoints permitted, prod secrets prohibited |
| **TESTING** | `testing` | 20 | `false` | Automated QA test suites, synthetic data endpoints, prod secrets prohibited |
| **STAGING** | `staging` | 30 | `false` | Pre-production mirror, staging webhooks, prod secrets prohibited |
| **PRODUCTION** | `production` | 40 | `true` | Live runtime integrations, strict HTTPS required, loopback/localhost prohibited, dev secrets prohibited, privileged role required |

---

## Configuration Validation Engine

The `IntegrationConfigValidationEngine` classifies configuration candidates into 4 structured outcomes:

| Validation Status | Description | Activation Permitted? |
| :--- | :--- | :--- |
| **VALID** | Passed all provider schema checks, credential checks, and policy rules clean. | Yes |
| **WARNING** | Passed all critical checks, but non-blocking observations exist (e.g., optional webhook missing, downstream reverse promotion). | Yes |
| **INVALID** | Critical validation errors present (e.g., insecure HTTP endpoint in production, missing required provider fields, schema violations). | **No (Blocked)** |
| **BLOCKED** | Severe security violation detected (e.g., cross-environment credential leakage attempt, decommissioned instance configuration). | **No (Blocked)** |

### Security & Policy Rules Enforced:
- **Protocol Enforcement:** Production environment rejects insecure `http://` URLs. All endpoints must use `https://`.
- **Network Boundary Checks:** Production environment prohibits `localhost`, `127.0.0.1`, and loopback hostnames.
- **Cross-Environment Credential Segregation:**
  - Production configurations cannot reference development, sandbox, or mock credentials.
  - Development and testing configurations cannot reference live production vault credentials.
- **Secret Redaction:** Configuration payloads are strictly non-secret. Any parameters containing raw passwords or tokens in configuration JSON are rejected or masked.

---

## Configuration Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Create / Clone
    DRAFT --> VALIDATING : Trigger Validation
    VALIDATING --> VALID : All Checks Passed
    VALIDATING --> DRAFT : Findings with Errors (INVALID)
    VALIDATING --> DRAFT : Critical Violation (BLOCKED)
    VALID --> ACTIVE : Activate in Runtime
    ACTIVE --> DEACTIVATED : New Version Activated / Manual Deactivate
    DEACTIVATED --> [*]
```

- **Atomic Activation:** When a new configuration is activated in an environment for an integration instance, any existing active configuration for that same pair is atomically transitioned to `DEACTIVATED` (`is_active = false`), guaranteeing exactly one active configuration per instance tier.

---

## Safe Configuration Promotion Engine

The promotion engine coordinates transitioning verified configurations across environments without blind payload copying:

1. **Source Active Verification:** Ensures source environment has an active, valid configuration.
2. **Pre-Flight Simulation:** Computes the field-level diff between target active state and proposed configuration.
3. **Target Override Specialization:** Allows injecting target-specific parameters (e.g., environment webhook targets, regional callbacks).
4. **Credential Isolation:** Preserves target environment vault credential references. Raw credentials are never copied from the source tier.
5. **Production Gatekeeping:** Promoting into a Production environment strictly requires:
   - Authenticated role of `SUPER_ADMIN` or `COMPANY_OWNER`.
   - Explicit confirmation checkbox (`confirmProductionPromotion = true`).
   - Clean target validation status.

---

## Database DDL Schema (PostgreSQL)

Module 27 tables added to `src/main/resources/schema.sql`:

1. `integration_environments`: Environment entities, tiers, order indices, and tenant scope.
2. `integration_environment_configs`: Versioned configuration records with JSON metadata and vault references.
3. `integration_config_validations`: Structured findings and diagnostic results.
4. `integration_config_promotions`: Promotion pipeline execution and audit records.
5. `integration_config_audits`: Operational audit log entries with sanitized descriptions.

---

## REST API Endpoints

All endpoints are mapped under `/api/v1/integrations/environments` and secured with Spring Security and multi-tenant isolation:

### Environment Management
- `GET /api/v1/integrations/environments` — List active environments for authenticated tenant.
- `GET /api/v1/integrations/environments/{id}` — Retrieve environment details.
- `POST /api/v1/integrations/environments` — Create a new logical environment.
- `PUT /api/v1/integrations/environments/{id}` — Update environment metadata.
- `DELETE /api/v1/integrations/environments/{id}` — Archive environment (Production tier protected).
- `GET /api/v1/integrations/environments/health` — Environment configuration health summary & KPIs.
- `GET /api/v1/integrations/environments/compare` — Compare configurations across two environments.
- `GET /api/v1/integrations/environments/audits` — List sanitized configuration audit logs.

### Environment Configurations
- `GET /api/v1/integrations/environments/{envId}/configs` — List configurations for an environment.
- `GET /api/v1/integrations/environments/{envId}/configs/{configId}` — Get specific configuration details.
- `GET /api/v1/integrations/environments/{envId}/configs/instance/{instanceId}` — Get active or latest config for instance.
- `POST /api/v1/integrations/environments/{envId}/configs` — Create a new draft configuration.
- `PUT /api/v1/integrations/environments/{envId}/configs/{configId}` — Update draft configuration.
- `POST /api/v1/integrations/environments/{envId}/configs/{configId}/validate` — Execute validation engine.
- `GET /api/v1/integrations/environments/{envId}/configs/{configId}/preview` — Preview diff against active config.
- `POST /api/v1/integrations/environments/{envId}/configs/{configId}/activate` — Activate configuration into runtime.
- `POST /api/v1/integrations/environments/{envId}/configs/{configId}/deactivate` — Deactivate active configuration.
- `POST /api/v1/integrations/environments/{envId}/configs/instance/{instanceId}/rollback` — Roll back to previous version.
- `GET /api/v1/integrations/environments/{envId}/configs/instance/{instanceId}/history` — Version history.

### Promotion Pipeline
- `POST /api/v1/integrations/environments/promotions/preview` — Preview promotion safety & diffs.
- `POST /api/v1/integrations/environments/promotions/execute` — Execute verified configuration promotion.
- `GET /api/v1/integrations/environments/promotions` — List recent promotion execution logs.
- `GET /api/v1/integrations/environments/promotions/instance/{instanceId}` — Promotion logs for an instance.

---

## Verification & Automated Test Coverage

The module is verified via focused automated test suites covering:

1. `IntegrationEnvironmentServiceTest` (5 tests):
   - Automatic seeding of default environments (DEV, TEST, STAGING, PROD).
   - Creation of custom environments with uniqueness enforcement.
   - Rejection of duplicate environment keys.
   - Production environment protection against archiving.
   - Cross-tenant environment access rejection.
2. `IntegrationConfigValidationEngineTest` (6 tests):
   - Valid production configuration passes clean.
   - Insecure HTTP endpoints in production rejected (`INSECURE_HTTP_URL`).
   - Localhost / loopback addresses in production rejected (`LOCAL_HOST_PROHIBITED`).
   - Development credentials in production blocked (`CROSS_ENV_CREDENTIAL_LEAK`).
   - Production credentials in development blocked (`CROSS_ENV_CREDENTIAL_LEAK`).
   - Decommissioned instance configuration blocked (`INSTANCE_DECOMMISSIONED`).
3. `IntegrationEnvironmentConfigServiceTest` (5 tests):
   - Incremented version draft configuration creation.
   - Atomic deactivation of previous active configuration during activation.
   - Rejection of activation for configurations marked `INVALID`.
   - Rollback restoring previous version parameters into a new active version.
   - Cryptographic secret redaction in returned DTOs and diffs.
4. `IntegrationConfigPromotionServiceTest` (4 tests):
   - Promotion preview identifying planned diffs and checking rules.
   - Rejection of standard `USER` role when promoting to Production.
   - Enforcement of explicit confirmation flag for Production promotions.
   - Successful promotion execution with target credential override and audit logging.
5. `IntegrationEnvironmentControllerTest` (5 tests):
   - Environment listing, creation, health metrics, and comparison endpoints.
   - Unauthenticated request rejection with `AccessDeniedException`.
6. `IntegrationPromotionControllerTest` (3 tests):
   - Promotion preview and execution endpoints contract verification.
   - Unauthenticated request rejection.
