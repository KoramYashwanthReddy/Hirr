# GATEWAY AND INTERNAL TRUST BOUNDARY POLICY
## Perimeter Enforcement, Header Sanitization, and Inter-Service HMAC Authentication

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Gateway Perimeter Defenses

1. **Header Sanitization:** All incoming requests from public networks pass through `GatewayHeaderSanitizationFilter`. Untrusted headers matching `UNTRUSTED_EXTERNAL_HEADERS` (`X-Internal-Service-Key`, `X-Tenant-ID`, `X-Caller-Service`, `X-User-Roles`, etc.) are stripped by `SanitizedHeaderHttpServletRequestWrapper`.
2. **CRLF Injection Prevention:** Header values containing `` or `
` characters are sanitized to prevent HTTP Response Splitting.
3. **Internal Route Quarantine:** External ingress attempting to reach `/internal/**` directly is intercepted at the gateway and rejected with HTTP 403 Forbidden (`FORBIDDEN_INTERNAL_ROUTE`).

---

## 2. Internal Service-to-Service Authentication

Internal communication between microservices uses time-bound cryptographic HMAC signatures:
- **Headers:** `X-Internal-Signature`, `X-Internal-Timestamp`, `X-Internal-Nonce`, `X-Caller-Service`.
- **Payload Signed:** `callerService + ":" + timestampMs + ":" + method + ":" + path + ":" + nonce`.
- **Freshness Window:** Timestamp must be within 5 minutes of current server time (max allowed skew: 300,000 ms).
- **Anti-Replay Protection:** `ReplayNonceGuard` caches nonces in memory. If a duplicate nonce arrives within the active replay window, the call is rejected as an active replay attack.
