# MODULE 40 — GOVERNANCE, SUPER ADMIN, AUDIT LOGS & FEATURE FLAGS AUDIT

## 1. Executive Summary

HirrApp possesses rich governance, audit, and feature flag implementations embedded within the monolithic backend across `com.hyrrapp.modules.superadmin` and `com.hyrrapp.modules.featureflag`.
Specifically:
1. **Super Admin & Platform Governance**: Handled via `CanonicalPlatformGovernanceController` (`/api/v1/admin/platform`, `/api/super-admin/governance`), `SuperAdminController`, `SystemHealthAdminController`, and `PlatformGovernanceServiceImpl`.
2. **Audit Logging & Cryptographic Integrity**: Managed via `CanonicalAuditController` (`/api/v1/audit/events`, `/api/super-admin/audit-events`), `SuperAdminAuditLog`, `SuperAdminAuditLogServiceImpl`, and `AuditIntegrityAndComplianceServiceImpl`. It features HMAC-SHA256 hash chaining (`GENESIS_BLOCK` forward chaining) to guarantee tamper-evident audit trails.
3. **Feature Flags & Targeting**: Managed via `SuperAdminFeatureFlagController` (`/api/v1/admin/feature-flags`), `FeatureEvaluationController` (`/api/v1/features/evaluate`), `FeatureFlag`, `FeatureFlagRollout`, and `FeatureEvaluationServiceImpl`.

Currently, these capabilities run in the monolith core, which tightly couples administrative policy to monolith deployments, lacks an independent deployment boundary, and risks audit loss if monolithic persistence degrades.

To fulfill Module 40, we establish **`hyrrapp-governance-service`** on **Port 8092** within the microservices aggregator reactor (`services/pom.xml`). The service extracts and centralizes platform governance, cryptographic audit log verification, and feature flag evaluation, while maintaining backward-compatible gateway routing (`cutoverGovernance`) and strict isolation from PostgreSQL port 5432.

---

## 2. Existing Governance Functionality & Endpoints

| Domain | Controller | Base Path | Roles | Purpose |
|---|---|---|---|---|
| **Platform Governance** | `CanonicalPlatformGovernanceController` | `/api/v1/admin/platform`, `/api/super-admin/governance` | `SUPER_ADMIN` | Global settings, maintenance mode toggles, system operational tasks, platform reset safeguards |
| **System Health** | `SystemHealthAdminController` | `/api/v1/admin/system-health` | `SUPER_ADMIN`, `ADMIN` | Database diagnostics, memory metrics, cluster health, uptime |
| **Audit Logs** | `CanonicalAuditController` | `/api/v1/audit/events`, `/api/super-admin/audit-events` | `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` | Multi-dimension audit queries, correlation search, CSV export |
| **Audit Integrity** | `CanonicalAuditController` | `/api/v1/audit/events/integrity` | `SUPER_ADMIN`, `ADMIN` | Cryptographic verification of unbroken HMAC-SHA256 hash chains |
| **Feature Flags** | `SuperAdminFeatureFlagController` | `/api/v1/admin/feature-flags` | `SUPER_ADMIN`, `ADMIN` | CRUD for flags, emergency toggle, percentage rollout, category & environment scopes |
| **Feature Evaluation**| `FeatureEvaluationController` | `/api/v1/features/evaluate` | Authenticated / Public | Real-time flag evaluation for caller context (user, tenant, role, percentage) |

---

## 3. Existing Audit Event Architecture

* **Entity**: `SuperAdminAuditLog` (`super_admin_audit_logs` table).
* **Key Fields**:
  * `eventRef`: Formatted string `AUD-yyyyMMdd-XXXXXXXX`.
  * `actorId`, `actorEmail`: Identification of the administrative actor or `SYSTEM`.
  * `targetId`, `targetEmail`: Resource or user affected.
  * `action`: Action verb (e.g. `USER_SUSPENDED`, `COMPANY_VERIFIED`, `SETTING_UPDATED`).
  * `category`: Categorized by `AuditCategory` (`AUTHENTICATION`, `AUTHORIZATION`, `TENANT_GOVERNANCE`, `PLATFORM_ADMINISTRATION`, etc.).
  * `outcome`: Explicit `SUCCESS`, `FAILURE`, `REJECTED`.
  * `severity`: `INFO`, `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.
  * `correlationId`: Distributed tracing correlation identifier.
  * `previousHash` & `integrityHash`: HMAC-SHA256 signature chained to previous block.
* **Integrity Guarantee**:
  * `AuditIntegrityAndComplianceServiceImpl` verifies unbroken chain: $H_n = \text{HMAC}(H_{n-1} \mid \text{eventRef} \mid \text{timestamp} \mid \text{actor} \mid \text{action} \mid \text{outcome} \mid \text{severity})$.

---

## 4. Existing Feature Flag Implementation

* **Entity**: `FeatureFlag` (`feature_flags` table).
* **Evaluation Dimensions**:
  * Global enabled/disabled state (`enabled`).
  * Status (`ACTIVE`, `DISABLED`, `PILOT`, `ARCHIVED`).
  * Percentage rollout (`rolloutPercentage` 0–100%) computed via deterministic murmur/hash of `userId` + `flagKey`.
  * Environment targeting (`Production`, `Staging`, `Development`).
  * Tenant and role targeting rules.

---

## 5. Security & Permission Gaps in Legacy Monolith

1. **Monolith Coupling**: Administrative operations directly query monolith entities (`User`, `Company`, `JobPosting`), creating cross-domain database coupling.
2. **Missing Independent Deployment**: Updating a feature flag or governance policy requires building or restarting the monolith.
3. **Audit Event Loss Risk**: In the monolith, failures in audit persistence are caught with broad `try-catch` blocks that can drop audit records without an independent durable queue.

---

## 6. Migration & Extraction Strategy

1. **Extract `hyrrapp-governance-service`**:
   * Port 8092.
   * Autonomous Spring Boot 4.1.1 microservice.
   * Single-writer ownership of `governance_platform_settings`, `governance_audit_logs`, and `governance_feature_flags`.
2. **Gateway Cutover Routing**:
   * Add `cutoverGovernance` flag to `GatewayProperties` and `GatewayRouteRegistry`.
   * Direct `/api/v1/superadmin/**`, `/api/v1/admin/platform/**`, `/api/v1/audit/events/**`, and `/api/v1/admin/feature-flags/**` to `governance:8092`.
3. **Safety Restrictions**:
   * Absolute ban on PostgreSQL port 5432. All tests and runtime verification use isolated test databases.
