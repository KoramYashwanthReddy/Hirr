# Notification & Email Gateway Route Inventory & Security Matrix

**Document Reference:** `HIRR-NOTIF-MOD-05-ROUTES`  
**Module Identifier:** `Module 05` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** HirrApp Edge Gateway (`services/hyrrapp-gateway`)  
**Author:** Principal Microservices Architect, API Gateway Specialist, Security Engineer  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 05  

---

## 1. Verified Gateway Route Inventory

The Edge Gateway exposes a canonical route inventory registered in `GatewayRouteRegistry.java` and proxied via `GatewayForwardingService`.

| Route ID | Public Path Pattern | Allowed HTTP Methods | Target Destination (Cutover=false) | Target Destination (Cutover=true) | Path Transformation | Required Auth | Authorization Roles | Rate Limit Tier | Verification Status |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `notifications` | `/api/notifications/**` | `GET`, `POST`, `PATCH`, `DELETE` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough (Preserve Path) | Bearer JWT | Authenticated User | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notifications-v1` | `/api/v1/notifications/**` | `GET`, `POST`, `PATCH` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | Authenticated User | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-preferences` | `/api/notification-preferences/**` | `GET`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | Authenticated User | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-preferences-v1`| `/api/v1/notification-preferences/**`| `GET`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | Authenticated User | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-deliveries` | `/api/admin/notification-deliveries/**`| `GET`, `POST` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-deliveries-v1`| `/api/v1/admin/notification-deliveries/**`| `GET`, `POST` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-control-center`| `/api/admin/notification-control-center/**`| `GET`, `POST`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-control-center-v1`| `/api/v1/admin/notification-control-center/**`| `GET`, `POST`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-policies` | `/api/admin/notification-policies/**` | `GET`, `POST`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-policies-v1` | `/api/v1/admin/notification-policies/**` | `GET`, `POST`, `PUT` | `core` (`:8081`) | `notification` (`:8082`) | Passthrough | Bearer JWT | `ADMIN`, `SUPER_ADMIN`, `COMPANY_ADMIN` | `STANDARD_API` | **CONFIRMED (PASS)** |
| `notification-internal` | `/internal/v1/notifications/**` | `POST` | Blocked External | `notification` (`:8082`) | Passthrough | Service Key | `INTERNAL_SERVICE` | `FAST_API` | **CONFIRMED (PASS)** |

---

## 2. Gateway Security & Header Sanitization Policy

### 2.1 Stripping Untrusted Inbound Headers (`GatewayHeaderSanitizationFilter`)
External clients must NEVER spoof downstream security context. The filter strictly intercepts incoming requests and strips:
- `X-User-Id`
- `X-Tenant-Id`
- `X-User-Roles`
- `X-Workspace-Id`
- `X-Caller-Service`
- `X-Internal-Service-Key`

### 2.2 Trusted Identity Propagation
Only upon successful verification of the client's Bearer JWT by `GatewayJwtValidator` does the gateway append trusted downstream identity headers:
- `X-Forwarded-User-Id`: Extracted `sub` claim.
- `X-Forwarded-User-Email`: Extracted `email` claim.
- `X-Forwarded-User-Roles`: Extracted `roles` list.
- `X-Forwarded-Tenant-Id`: Extracted `tenant_id` claim.
