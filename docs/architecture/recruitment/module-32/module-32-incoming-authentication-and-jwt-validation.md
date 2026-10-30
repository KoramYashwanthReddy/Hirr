# Module 32: Incoming Authentication & JWT Validation

## 1. Authentication Lifecycle & Trust Architecture
All incoming user requests pass through the Spring Security filter chain where `JwtAuthenticationFilter` intercepts the HTTP `Authorization: Bearer <token>` header.

```
Incoming Request -> [JwtAuthenticationFilter]
                          |
                          v (Extract Bearer Token)
                    [JwtTokenProvider.validateUserToken()]
                          |
           +--------------+--------------+
           |                             |
      (Valid User JWT)             (Invalid / Service JWT)
           |                             |
           v                             v
[CustomUserDetailsService]        [SecurityContext Cleared]
           |                             |
           v                             v
[SecurityContextHolder Populated] [Anonymous / 401 Unauthorized]
```

---

## 2. Hardened JWT Validation Rules (Module 32)
`JwtTokenProvider` validates the following cryptographic and claim properties:

1. **Algorithm Whitelist:** Must strictly use HMAC signing (`HS256`, `HS384`, `HS512`). Any token presenting `none` or an asymmetric algorithm is rejected immediately.
2. **Key Entropy:** Secret keys must contain at least 256 bits of cryptographic entropy; weak secrets cause application initialization failure.
3. **Subject Claim (`sub`):** Must be present and non-blank (typically candidate/user email).
4. **Token Type Claim (`typ`):**
   - User tokens contain `typ: "USER"`.
   - `validateUserToken()` strictly rejects tokens with `typ: "SERVICE"`, preventing service credentials from being abused on user-facing APIs.
5. **Issuer Claim (`iss`):**
   - User tokens are issued by `iss: "hyrrapp"`.
   - Service tokens are issued by `iss: "hyrrapp-service"`.
   - Mismatched issuers are rejected when strict issuer validation is configured.
6. **Audience Claim (`aud`):**
   - User tokens are scoped for `aud: "hyrrapp-api"`.
   - Service tokens are scoped for target services (e.g. `aud: "hirrapp-monolith"`).
7. **Expiration (`exp`) & Not-Before (`nbf`):**
   - Tokens with `exp < now - clockSkew` or `nbf > now + clockSkew` are rejected.

---

## 3. Session Revocation & Invalidation
Even if a JWT is mathematically valid, `JwtAuthenticationFilter` validates the session against `UserSessionService` and `TokenBlacklistService`. If a user logs out or an administrator revokes a session, the token is rejected and access denied.

