# Notification Security & Regression Verification (Module 39)

## 1. Security Architecture & Threat Model
The HirrApp Notification Service implements defense-in-depth across authentication, role-based authorization, strict multi-tenant isolation, and data privacy sanitization.

## 2. Authentication & JWT Validation
1. **JWT Verification**:
   - Cryptographically validates HMAC-SHA256 signatures with minimum 32-byte secret.
   - Extracts subject (`email`), claims (`userId`, `role`, `companyId`), and issuer (`hyrrapp-identity-service`).
   - Rejects unauthenticated requests (`401 Unauthorized`) and forged/tampered tokens (`401 Unauthorized`).
2. **Service-to-Service Trusted Header Propagation**:
   - Microservices communicating behind the edge gateway supply `X-Internal-Service-Key`.
   - Identity headers (`X-User-Id`, `X-User-Email`, `X-Company-Id`, `X-User-Role`) are accepted only when accompanied by a valid internal service key, preventing header spoofing attacks.

## 3. Role-Based Access Control (RBAC)
Endpoints are protected using declarative `@PreAuthorize` expressions:
- Standard user routes (`/api/notifications/**`, `/api/notification-preferences/**`) require authenticated user context.
- Recovery, audit, and operational endpoints (`/api/admin/observability/recovery/**`) require elevated roles:
  `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")`
- Validated via `Module39EndToEndMicroservicesIntegrationTest`:
  - Standard user with `ROLE_USER` attempting to change recovery mode -> `403 Forbidden`.
  - Administrator with `ROLE_SUPER_ADMIN` accessing status and mode changes -> `200 OK`.

## 4. Multi-Tenant Data Isolation
1. **ThreadLocal Tenant Context (`InternalTenantContext`)**:
   - Bound during request authentication filter; cleared cleanly in `finally` blocks.
2. **Read Isolation**:
   - User belonging to Tenant 10 querying notification owned by Tenant 20 receives `404 Not Found` (zero tenant leakage).
3. **Write Isolation**:
   - Calling `createNotification` with mismatched tenant identifier throws `AccessDeniedException` before reaching the repository layer.

## 5. Sensitive Data Sanitization & Log Privacy
1. **Token & Secret Redaction**:
   - `NotificationConsentPolicyEvaluator.sanitizeSensitiveContent` replaces Bearer tokens, JWT strings, and credentials (`password=...`, `apiKey=...`) with `[REDACTED_TOKEN]` and `[REDACTED_SECRET]`.
2. **PII Masking**:
   - Recipient email addresses in operational logs are masked (e.g. `al***@example.com`).

