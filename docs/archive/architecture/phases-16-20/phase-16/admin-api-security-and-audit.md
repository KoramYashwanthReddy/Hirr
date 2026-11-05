# Module 16: Admin API Security, Privacy Sanitization & Audit Trail

## 1. Defense-in-Depth Access Control
Access to the Super Admin Notification Control Center is protected at three independent layers:
1. **API Gateway (`GatewayRouteRegistry.java`)**:
   - Routes `/api/admin/notification-control-center/**`, `/api/v1/admin/notification-control-center/**`, `/api/admin/notification-deliveries/**`, and `/api/v1/admin/notification-deliveries/**` require authenticated JWTs with roles `ADMIN` or `SUPER_ADMIN`.
2. **Spring Security Filter Chain (`NotificationSecurityConfiguration.java`)**:
   - `.requestMatchers("/api/admin/**", "/api/v1/admin/**").hasAnyRole("ADMIN", "SUPERADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")`
   - Unauthenticated requests receive `401 Unauthorized` JSON response.
   - Authenticated non-admin roles (`USER`, `RECRUITER`, `COMPANY_ADMIN`) receive `403 Forbidden` JSON response via the configured `accessDeniedHandler`.
   - `NotificationJwtAuthenticationFilter` rejects forged `X-User-Id` / `X-User-Role` headers unless accompanied by a valid `X-Internal-Service-Key`.
3. **Method-Level Security (`SuperAdminNotificationControlCenterController.java`)**:
   - `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")` enforced on the controller class.

## 2. Privacy Sanitization & Secret Redaction (`GET /failures`)
Super Admin operational troubleshooting requires visibility into why deliveries or events failed without turning the dashboard into a PII or credential leak vector:
- **Email Masking**: Recipient email addresses in `NotificationDeliveryRecord` are masked via `NotificationConsentPolicyEvaluator.maskEmail(...)` (e.g., `alice.candidate@example.com` -> `al***@example.com`).
- **Token & Secret Redaction**: `subject`, `failureReason`, and `lastError` strings pass through `NotificationConsentPolicyEvaluator.sanitizeSensitiveContent(...)`, replacing any embedded JWTs/Bearer tokens with `[REDACTED_TOKEN]` and any `password=`, `secret=`, `api_key=`, or `internal_service_key=` values with `$1=[REDACTED_SECRET]`.
- **No Raw Message Bodies**: Full notification message bodies (`Notification.message`) are never returned in the Control Center failure feed.

## 3. Administrative Read Audit Trail
Every invocation of `/registry`, `/inventory`, `/dashboard`, and `/failures` emits a structured audit log entry:
```
NOTIFICATION_CONTROL_CENTER_AUDIT action=READ_NOTIFICATION_OPERATIONAL_DASHBOARD actorId=1 actorRole=SUPERADMIN correlationId=... uri=/api/v1/admin/notification-control-center/dashboard query=window=24h,from=,to=
```

