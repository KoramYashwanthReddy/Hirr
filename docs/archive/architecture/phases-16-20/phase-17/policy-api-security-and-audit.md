# Module 17: Policy API Contracts, Security & Audit Trail

## 1. Administrative Policy Management Endpoints
Exposed by [`NotificationPolicyAdminController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/controller/NotificationPolicyAdminController.java) under `/api/admin/notification-policies` and `/api/v1/admin/notification-policies`:

| HTTP Method & Path | Purpose | Authorization |
| :--- | :--- | :--- |
| `GET /api/v1/admin/notification-policies` | Paginated list of policies (`search`, `status`, `scopeType`, `tenantId`, bounded `size <= 50`) | `SUPERADMIN`, `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` (own tenant only) |
| `GET /api/v1/admin/notification-policies/{policyKey}` | Retrieve active/latest policy definition | `SUPERADMIN`, `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` (own tenant only) |
| `GET /api/v1/admin/notification-policies/{policyKey}/history` | Retrieve immutable version history (`NotificationPolicyVersionResponse`) | `SUPERADMIN`, `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` (own tenant only) |
| `POST /api/v1/admin/notification-policies/validate` | Validate a proposed `NotificationPolicyRequest` without persisting | `SUPERADMIN`, `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` (own tenant only) |
| `POST /api/v1/admin/notification-policies/preview` | Dry-run evaluate a sample `PolicyEvaluationRequest` (with optional `proposedPolicy`) with zero side effects | `SUPERADMIN`, `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN` (own tenant only) |
| `POST /api/v1/admin/notification-policies` | Create a new draft policy (`v1`) | `SUPERADMIN`/`ADMIN` (all scopes); `COMPANY_ADMIN` (`TENANT_SCOPED` for own tenant) |
| `PUT /api/v1/admin/notification-policies/{policyKey}` | Update policy & create next version snapshot (`expectedLockVersion` checked -> `409 Conflict` if stale) | `SUPERADMIN`/`ADMIN` (all scopes); `COMPANY_ADMIN` (`TENANT_SCOPED` for own tenant) |
| `POST /api/v1/admin/notification-policies/{policyKey}/activate` | Atomically validate and activate latest policy version | `SUPERADMIN`/`ADMIN` (all scopes); `COMPANY_ADMIN` (`TENANT_SCOPED` for own tenant) |
| `POST /api/v1/admin/notification-policies/{policyKey}/deactivate` | Deactivate non-baseline policy | `SUPERADMIN`/`ADMIN` (all scopes); `COMPANY_ADMIN` (`TENANT_SCOPED` for own tenant) |
| `POST /api/v1/admin/notification-policies/{policyKey}/rollback/{targetVersion}` | Atomically restore historical version as a new traceable active version | `SUPERADMIN`/`ADMIN` (all scopes); `COMPANY_ADMIN` (`TENANT_SCOPED` for own tenant) |

## 2. Internal Service Policy Evaluation Endpoint
Exposed by [`InternalNotificationController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/controller/InternalNotificationController.java):
- `POST /internal/v1/notifications/policy-evaluate`:
  - Protected by `InternalNotificationAuthFilter` requiring a valid `X-Internal-Service-Key` and an allowlisted `X-Service-Name`.

## 3. Audit Trail & Sensitive-Data Protection
- Every policy creation, update, activation, deactivation, and rollback emits a structured `NOTIFICATION_POLICY_AUDIT` log entry with `action`, `policyKey`, `previousVersion`, `newVersion`, `scope`, `tenantId`, `actorId`, `actorRole`, `correlationId`, and sanitized `reason`.
- No arbitrary expression evaluation (SpEL, JS, SQL) is permitted; all policy conditions and actions are strictly typed enums validated against allowlists.

