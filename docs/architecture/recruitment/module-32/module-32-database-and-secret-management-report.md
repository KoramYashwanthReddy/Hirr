# Module 32: Database & Secret Management Report

## 1. Database Impact Assessment
Module 32 focuses exclusively on API gateway routing, token validation hardening, filter chain boundaries, and service-to-service access control.

- **New Database Tables:** Zero (`0`).
- **Modified Tables:** None.
- **Destructive DDL:** None.
- **Database Engine & Port:** PostgreSQL 15+ running on standard port `5432`.
- **Existing Persistence Reused:**
  - `users` & `company_users`: Provides user credentials, hashed passwords (BCrypt), and tenant associations.
  - `refresh_tokens`: Manages refresh token lifecycle and revocations.
  - `recruitment_reconciliation_logs` (Module 31): Audits consistency operations.

---

## 2. Secret Management & Key Hygiene

### 2.1 Signing Key Storage & Configuration
- JWT signing keys (`hyrrapp.jwt.secret`) and internal service credentials (`hyrrapp.services.internal-service-key`) are injected via environment variables:
  - `${HYRRAPP_JWT_SECRET}`
  - `${HYRRAPP_INTERNAL_SERVICE_KEY}`
- Fallback defaults in `application.yaml` are cryptographically verified to exceed the 256-bit minimum key length.
- **Git Hygiene:** No raw production secrets or private certificates are committed to Git.
- **Logging Hygiene:** `SafeHttpLoggingFilter` and `SecurityLogSanitizer` scrub `Authorization`, `X-Internal-Service-Key`, and JWT strings from console logs and MDC traces.

### 2.2 Key Rotation Protocol
1. **JWT Rotation:**
   - A newly generated 256-bit key can be deployed to the `hyrrapp.jwt.secret` environment variable.
   - Active user sessions that attempt to refresh receive newly signed tokens using the new key.
   - Previous tokens expire gracefully based on the 24-hour lifetime threshold.
2. **Internal Service Credential Rotation:**
   - Internal HMAC signatures support time-bound keys with dual-verification windows during rolling deployment cutovers.

