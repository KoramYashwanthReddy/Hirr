# IDENTITY & PROFILE SECURITY TEST MATRIX

**Document:** Security Certification and Threat Verification Matrix
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Certified

---

## 1. Security Invariants & Policy Verification

| Threat / Test Scenario | Policy & Defense Mechanism | Verification Method | Status |
|:---|:---|:---|:---|
| **SC-01: Missing JWT** | Requests to protected endpoints without Authorization header rejected with HTTP 401 | MockMvc test in Gateway & Services | **PASS** |
| **SC-02: Expired JWT** | Token parsed past expiration timestamp rejected with `ExpiredJwtException` | `Module29IdentityProfileIntegrationTest` | **PASS** |
| **SC-03: Invalid Signature** | Token signed with mismatched secret key rejected with `SignatureException` | `Module29IdentityProfileIntegrationTest` | **PASS** |
| **SC-04: Header Spoofing** | Public requests containing `X-Internal-Service-Key` or `X-Caller-Service` have headers stripped | `GatewayHeaderSanitizationFilter` test | **PASS** |
| **SC-05: Direct Internal Access** | Public external requests to `/internal/**` immediately blocked with HTTP 403 Forbidden | Gateway MockMvc test (`FORBIDDEN_INTERNAL_ROUTE`) | **PASS** |
| **SC-06: S2S Authentication** | Internal requests require valid `X-Internal-Service-Key` matching shared internal secret | `InternalProfileAuthFilter` test | **PASS** |
| **SC-07: S2S Caller Allowlist** | Internal requests rejected if `X-Caller-Service` is not in approved service list | `InternalProfileAuthFilter` test | **PASS** |
| **SC-08: Cross-User Profile Read** | User A cannot view User B's private profile; returns HTTP 401/403 | `ProfileSecurityConfiguration` test | **PASS** |
| **SC-09: Cross-User Profile Edit** | User A cannot modify User B's profile records; rejected by ownership guard | `Module29IdentityProfileIntegrationTest` | **PASS** |
| **SC-10: Token Replay Attack** | Revoked refresh tokens rejected and trigger revocation of all user tokens | `Module27IdentityServiceExtractionTest` | **PASS** |
| **SC-11: Password Security** | Passwords stored with BCrypt hashing; plain text never persisted or logged | Identity Service persistence tests | **PASS** |
| **SC-12: Error Redaction** | Internal stack traces and DB credentials never leaked in public error bodies | `GlobalExceptionHandler` test | **PASS** |
