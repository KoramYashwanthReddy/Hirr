# IDENTITY JWT AND TOKEN COMPATIBILITY SPECIFICATION

**Service:** `hyrrapp-identity-service`
**Module:** 27 of 50

---

## 1. Token Compatibility Contract

The extracted `IdentityJwtTokenProvider` preserves 100% backward compatibility with tokens consumed by:
1. `hyrrapp-gateway` (`GatewayJwtValidator`)
2. Monolith `JwtAuthenticationFilter`
3. Frontend clients (HTML / Vanilla JavaScript `localStorage.getItem("token")`)

---

## 2. Cryptographic Specifications

- **Signing Algorithm:** HMAC-SHA256 (`HS256`)
- **Key Material:** Externalized via `${JWT_SECRET}` (minimum 256 bits, base64 or UTF-8 decoded)
- **Token Expiration:** `${JWT_EXPIRATION_MS:86400000}` (24 hours default)
- **Refresh Token Validity:** `${JWT_REFRESH_EXPIRATION_MS:604800000}` (7 days default)

---

## 3. Claims Schema

```json
{
  "sub": "candidate@example.com",
  "userId": 101,
  "role": "USER",
  "firstName": "Jane",
  "lastName": "Doe",
  "iat": 1792863600,
  "exp": 1792950000
}
```

### Claim Definitions:
- `sub`: Canonical user email address (required, non-blank).
- `userId`: Numeric unique identifier of the user (scalar `Long`).
- `role`: User role name (`USER`, `ADMIN`, `EMPLOYER`, `RECRUITER`, `SUPER_ADMIN`).
- `firstName`: User given name.
- `lastName`: User family name.
- `iat`: Issue timestamp (seconds since Unix epoch).
- `exp`: Expiry timestamp (seconds since Unix epoch).

---

## 4. Runtime Security Enforcements (Module 26 Preserved)

1. **Explicit Algorithm Validation:** The parser strictly asserts that `jws.getHeader().getAlgorithm()` starts with `"HS"`. Unsigned tokens (`alg: none`) or asymmetric key confusion attacks (`RS256` signed with public key as HMAC) are immediately rejected.
2. **Subject Presence:** Missing or blank `sub` claim results in validation failure.
3. **Key Length Guard:** Keys with less than 32 bytes (256 bits) trigger startup `IllegalStateException`.\n