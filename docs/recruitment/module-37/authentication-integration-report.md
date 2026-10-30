# Module 37: Authentication Integration Report

## 1. Authentication Architecture Overview

The HirrApp recruitment platform employs a stateless, token-based authentication mechanism utilizing JSON Web Tokens (JWT) compliant with RFC 7519 and signed using HMAC-SHA256 / RSA cryptographic keys.

### Core Authentication Pipeline

```
[ Frontend Request ]
        │
        ▼ (HTTP Header: Authorization: Bearer <JWT>)
[ JwtAuthenticationFilter ]
        │
        ├── 1. Extract Bearer token from header
        ├── 2. Validate token signature & expiration (`JwtTokenProvider`)
        ├── 3. Extract claims: username, userId, globalRole, memberships
        └── 4. Instantiate `UserPrincipal` -> Set `SecurityContextHolder`
        │
        ▼
[ TenantContextFilter ]
        │
        ├── 1. Extract `X-Company-Id` header (if present)
        ├── 2. Validate user's authorized membership in target company
        └── 3. Bind tenant to `TenantContextHolder` (ThreadLocal)
```

---

## 2. JWT Token Structure & Verification

A validated recruitment token encapsulates:
- `sub`: User's primary email address
- `userId`: Numeric identifier in `users` table
- `role`: Primary account role (`ROLE_USER`, `ROLE_RECRUITER`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`)
- `companyMemberships`: Array of active company associations, each containing `companyId` and `companyRole` (`RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `COMPANY_ADMIN`, `COMPANY_OWNER`)
- `iat` & `exp`: Issued-at and expiration timestamps (strictly enforced)

### Verification Outcomes:
1. **Valid Token:** Authenticated request succeeds with HTTP 200/201.
2. **Missing Token:** Unauthenticated request rejected immediately with HTTP 401 Unauthorized.
3. **Expired Token:** Expired token rejected with HTTP 401 Unauthorized; frontend HTTP client initiates single-flight refresh flow.
4. **Forged Signature:** Token with tampered payload or altered key rejected with HTTP 401 Unauthorized.

