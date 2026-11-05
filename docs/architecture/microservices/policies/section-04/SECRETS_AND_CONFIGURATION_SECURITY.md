# SECRETS AND CONFIGURATION SECURITY POLICY
## Externalized Secret Management, Zero Hardcoding, and Diagnostic Sanitization

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Secret Hygiene Invariants

1. **Zero Hardcoded Production Credentials:** All production secrets (`JWT_SECRET`, database passwords, Redis credentials, OAuth client secrets, internal HMAC keys) are loaded strictly via environment variables.
2. **Fail-Fast on Missing Secrets:** Critical security keys (e.g. `JWT_SECRET`) have no default fallback; the application refuses to start if missing or under 256 bits.
3. **Sample/Example Hygiene:** `.env.example` and documentation files contain only sanitized placeholders (e.g. `your_jwt_secret_here`).
4. **Log & Diagnostic Redaction:** `SensitiveDataRedactor` intercepts logs and exception messages, replacing credentials, Bearer tokens, and connection strings with `[REDACTED]`.
5. **No History Rewrites:** No git history rewrites or destructive git commands are permitted.
