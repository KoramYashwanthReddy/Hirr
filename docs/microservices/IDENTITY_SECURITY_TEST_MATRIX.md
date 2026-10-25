# IDENTITY SECURITY TEST MATRIX

**Service:** `hyrrapp-identity-service`
**Module:** 27 of 50

---

## 1. Test Matrix Summary

| Test ID | Category | Scenario Description | Expected Outcome | Actual Result |
|:---|:---|:---|:---|:---:|
| SEC-01 | DB Safety | Attempt DB connection during test execution | Port 5432 is NOT contacted; H2 in-memory URL used | PASS |
| SEC-02 | Runtime | Actuator health probe verification | HTTP 200 OK with `status: UP` | PASS |
| SEC-03 | Registration | Register new user with valid details | User created, password BCrypt hashed, default role USER | PASS |
| SEC-04 | Registration | Register with duplicate email | HTTP 409 Conflict with clear error message | PASS |
| SEC-05 | Authentication | Login with valid credentials | HTTP 200 OK with valid JWT & SHA-256 refresh token | PASS |
| SEC-06 | Authentication | Login with incorrect password | HTTP 401 Unauthorized (`BadCredentialsException`) | PASS |
| SEC-07 | Refresh Token | Rotate valid refresh token | New JWT & new refresh token issued; old token revoked | PASS |
| SEC-08 | Anti-Replay | Present rotated/revoked refresh token | HTTP 401 Unauthorized; all user tokens revoked | PASS |
| SEC-09 | Password Reset | Request reset token and submit new password | Token expires in 15m; password updated; tokens revoked | PASS |
| SEC-10 | S2S Security | Anonymous access to `/internal/**` | HTTP 403 Forbidden | PASS |
| SEC-11 | S2S Security | S2S call with invalid `X-Internal-Service-Key` | HTTP 403 Forbidden | PASS |
| SEC-12 | S2S Security | S2S call with valid key & allowlisted caller | HTTP 200 OK with canonical `UserPrincipalDto` | PASS |
| SEC-13 | JWT Security | Token with null, blank, or malformed signature | `validateToken()` returns `false` | PASS |
| SEC-14 | JWT Security | Alg confusion (none / non-HS algorithm) | `validateToken()` returns `false` | PASS |\n