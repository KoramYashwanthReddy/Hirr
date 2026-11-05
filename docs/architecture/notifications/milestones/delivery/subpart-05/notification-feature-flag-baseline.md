# Module 43: Feature Flags, Progressive Delivery, Tenant-Safe Rollouts & Emergency Controls Baseline

## 1. Executive Summary & Audit Context
- **Inspection Date**: 2026-11-01
- **Architectural Scope**: `services/hyrrapp-notification-service`, `services/hyrrapp-common`, `services/hyrrapp-gateway`, `services/hyrrapp-billing-service`.
- **Target**: Design, implement, verify, and document a secure, auditable, tenant-aware feature flag and emergency control architecture for HirrApp Notification & Email Microservices.

During early phases of backend development, an initial monolithic feature flag implementation (`com.hyrrapp.modules.featureflag`) existed for web recruitment features. However, as independent microservices were established in `services/` (Modules 24 through 42), the `hyrrapp-notification-service` lacked a dedicated, microservice-native feature flag and progressive rollout engine.

Operational controls such as disabling a malfunctioning delivery channel, rolling out a new email template engine to a 10% pilot cohort, or activating webhooks for a specific tenant required either direct code deployments or coarse environment variable restarts.

Module 43 establishes a first-class **Notification Feature Flag & Emergency Control Engine** natively in `hyrrapp-notification-service`, backed by persistent storage, Redis caching, deterministic percentage hashing, tenant isolation, and strict RBAC governance.

---

## 2. Existing Feature Control Inventory

| Feature / Control | Current Implementation | Evaluation Location | Configuration Source | Tenant Awareness | Authorization | Auditability | Failure Behavior | Recommended Action |
|:---|:---|:---|:---|:---|:---|:---|:---|:---|
| **Notification Catalog Features** | `NotificationFeatureCatalogImpl.java` | `NotificationDecisionEngine.java` | Hardcoded in-memory feature catalog | None (Global catalog) | Read-only | None | Fixed catalog | Extend with dynamic feature flag status |
| **Notification Channels** | `NotificationChannel.java`, `NotificationChannelDefinition` | `NotificationChannelSelector.java` | In-memory enum & catalog | None | System-level | None | Channel active | Implement operational killswitch per channel |
| **Monolithic Feature Flags** | `com.hyrrapp.modules.featureflag` | Monolith core controllers | PostgreSQL tables (`feature_flags`, `company_overrides`) | Yes (`company_id`) | SuperAdmin | Entity audit | Fallback to false | Microservice-native reimplementation in `hyrrapp-notification-service` |
| **Subscription Entitlements** | `NotificationEntitlementEnforcer.java` | Notification Dispatcher | Billing subscription projections | Yes (`company_id`) | System & Tenant | Reconciled audit | Denied (Fail-safe) | Retain strict independence from feature flags |
| **Emergency Recovery Modes** | `NotificationRecoveryStateService.java` | Recovery reconciler | Redis / JPA state | Yes (`tenant_id`) | Admin | Audit log | Standard mode | Align with emergency killswitch precedence |

---

## 3. Confirmed Inconsistencies & Architectural Gaps

1. **Absence of Progressive Rollout Capability**:
   The notification service previously had no mechanism to roll out a new channel (e.g. WebPush, WhatsApp, or Webhooks) to a controlled percentage of tenants (e.g. 10% -> 25% -> 50% -> 100%).
2. **Lack of Instant Emergency Kill Switches**:
   If an external webhook provider or delivery transport experienced outages, operators had no immediate way to trigger a targeted killswitch without affecting unrelated notification types or requiring application redeployment.
3. **Confusion between Entitlements and Feature Flags**:
   Prior to this module, developers sometimes conflated whether a capability was a subscription entitlement (which requires a paid tier) versus a feature flag (which controls operational exposure).
4. **Cache Invalidation Drift**:
   Changes to operational flags must propagate within seconds across all service instances without requiring full cache flushes (`FLUSHALL`/`FLUSHDB`).

---

## 4. Chosen Implementation Strategy

1. **Dedicated Domain Entity & Repository**:
   Create `NotificationFeatureFlagEntity`, `NotificationTenantOverrideEntity`, and `NotificationFlagAuditEntity` backed by JPA and PostgreSQL / H2 in `hyrrapp-notification-service`.
2. **Centralized Evaluation Engine (`NotificationFeatureFlagService`)**:
   Implements deterministic hashing (SHA-256 % 100) for percentage rollouts, strict precedence hierarchy, and safe fallbacks.
3. **Precedence Hierarchy**:
   `SYSTEM_SAFETY` -> `EMERGENCY_KILL_SWITCH` -> `TENANT_OVERRIDE` -> `PERCENTAGE_ROLLOUT` -> `GLOBAL_DEFAULT`.
4. **Administrative Controller (`AdminFeatureFlagController`)**:
   Provides `/api/admin/feature-flags` with full RBAC (`ADMIN`, `SUPERADMIN`), change reasoning, and instant killswitch toggle.
5. **Workflow Integration**:
   Integrate with `NotificationChannelSelector` and delivery pipeline to honor emergency killswitches for optional channels (e.g., `notification.channel.webhook.enabled`).

