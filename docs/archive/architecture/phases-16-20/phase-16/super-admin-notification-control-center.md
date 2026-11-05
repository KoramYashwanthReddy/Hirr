# Module 16: Super Admin Notification Control Center Architecture

## 1. Executive Summary
Module 16 establishes the **Super Admin Notification Control Center, Global Registry & Operational Dashboard** for HirrApp. Rather than creating an isolated UI or fabricated metrics, the Control Center integrates directly with `hyrrapp-notification-service` and the existing Super Admin MPA/SPA portal (`/app/superadmin/notification-control-center/`), providing read-only, privacy-sanitized, and traceable operational visibility into platform-wide notification architecture.

## 2. Repository & Architectural Baseline Findings
During Step 1 inspection of the repository, the following existing components were verified and reused:
- **Existing Super Admin Portal (`frontend/app/superadmin/`)**:
  - Uses shared left navigation (`frontend/app/superadmin/components/sidebar/sidebar.js`) and top workspace layout (`frontend/app/superadmin/style.css`).
  - Existing `/app/superadmin/communications/` view provides email template & broadcast history management via `/api/admin/notification-deliveries`.
  - Added a dedicated **Notification Control** navigation entry (`#nav-notification-control-center`) under `PLATFORM MANAGEMENT` pointing to `/app/superadmin/notification-control-center/`.
- **API Gateway Routing (`services/hyrrapp-gateway`)**:
  - `GatewayRouteRegistry.java` routes `/api/admin/notification-deliveries/**`, `/api/v1/admin/notification-deliveries/**`, `/api/admin/notification-control-center/**`, and `/api/v1/admin/notification-control-center/**` to `hyrrapp-notification-service` with `rolesAllowed = List.of("ADMIN", "SUPER_ADMIN")`.
- **Notification Domain & Persistence (`services/hyrrapp-notification-service`)**:
  - Reuses `Notification` (`notifications`), `NotificationDeliveryRecord` (`notification_delivery_records`), `NotificationConsumerInbox` (`notification_consumer_inbox`), `NotificationConsentPolicyEvaluator`, `NotificationEmailProperties`, and `NotificationRetentionProperties`.

## 3. Control Center Component Architecture

```
+-------------------------------------------------------------------------+
| Super Admin Browser (/app/superadmin/notification-control-center/)      |
|  - index.html, style.css, api.js (AbortController + seq guard), script.js|
+------------------------------------+------------------------------------+
                                     | Bearer JWT (SUPERADMIN / SUPER_ADMIN)
                                     v
+-------------------------------------------------------------------------+
| API Gateway (hyrrapp-gateway :8080)                                     |
|  - GatewayRouteRegistry: /api/v1/admin/notification-control-center/**   |
|  - Compatible alias: /api/v1/admin/notification-deliveries/control-center|
+------------------------------------+------------------------------------+
                                     |
                                     v
+-------------------------------------------------------------------------+
| hyrrapp-notification-service (:8089)                                    |
|  - SuperAdminNotificationControlCenterController                        |
|      * GET /registry   (Global Notification Registry v1)                |
|      * GET /inventory  (Service & Dependency Live Inventory)            |
|      * GET /dashboard  (Time-Windowed Operational Metrics)              |
|      * GET /failures   (PII-Masked & Secret-Redacted Failure Inspector) |
|  - SuperAdminNotificationControlCenterService                           |
|  - NotificationConsentPolicyEvaluator (maskEmail + sanitizeSensitive)   |
+-------------------------------------------------------------------------+
```

## 4. Separation of Concerns: Operational Visibility vs. Mutation
All Control Center endpoints in Module 16 are strictly **read-only (`GET` with `@Transactional(readOnly = true)`)**:
- No raw message bodies or unmasked recipient email addresses are exposed.
- Every Super Admin read request emits a structured `NOTIFICATION_CONTROL_CENTER_AUDIT` log entry recording `action`, `actorId`, `actorRole`, `correlationId`, `uri`, and `query`.

