# AUTHENTICATION AND JWT SECURITY POLICY
## Stateless Cryptographic Token Validation, Claims Integrity, and Session Lifecycle

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. JWT Security Architecture

HirrApp implements stateless JWT authentication via `io.jsonwebtoken` (JJWT 0.12+):
1. **Cryptographic Key Material:** The signing key is initialized from `${JWT_SECRET}`. The key must contain at least 256 bits (32 bytes) of entropy; weak or short keys are rejected at startup with `IllegalStateException`.
2. **Explicit Algorithm Validation:** The validator verifies that the token header specifies an authorized HMAC algorithm (`HS256`, `HS384`, `HS512`). Tokens using `alg: none` or asymmetric public keys are rejected immediately.
3. **Mandatory Claims Integrity:** Every valid token must include a non-blank `subject` claim (user email), `userId`, and `role`. Missing claims trigger immediate rejection.
4. **Expiration Enforcement:** Expired tokens are rejected without logging stack traces (`log.debug("JWT validation failed: token expired")`).
5. **Session Revocation Guard:** Validated JWTs are checked against `UserSessionService.isSessionValid(...)` to support immediate token blacklisting and logout revocation.

---

## 2. Password & Credential Storage

- **Algorithm:** BCrypt with standard adaptive cost factor (`BCryptPasswordEncoder`).
- **Plaintext Storage:** Zero plaintext passwords stored in database or logs.
- **Enumeration Defense:** Generic error messages returned during failed login (`"Invalid email or password"`).
