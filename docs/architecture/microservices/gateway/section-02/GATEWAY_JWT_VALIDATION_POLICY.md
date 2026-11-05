# Gateway JWT Validation Policy

## 1. Scope & Perimeter Responsibilities

The HirrApp API Gateway serves as the single entry perimeter for all external client traffic.
Under this policy, every inbound request mapped through the gateway is evaluated against its registered route definition in [`GatewayRouteRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java) before any forwarding occurs.

---

## 2. Validation Policy Invariants

### 2.1 Cryptographic Signature & Algorithm
1. **Permitted Algorithms:** HMAC-SHA family exclusively (`HS256`, `HS384`, `HS512`).
2. **Prohibited Algorithms:**
   - Any token header declaring `alg: none` is immediately rejected.
   - Any token header declaring asymmetric algorithms (`RS*`, `ES*`, `PS*`) is rejected to prevent algorithm substitution attacks against symmetric secrets.
3. **Key Material Integrity:**
   - Sourced via externalized environment configuration (`hyrrapp.jwt.secret` / `JWT_SECRET`).
   - The key must contain at least 256 bits of entropy (32 bytes). Shorter keys cause startup failure.

### 2.2 Expiration & Clock Skew Allowance
1. **Expiration Verification:** Tokens where `exp <= (current_time - clock_skew)` are rejected with HTTP 401 `TOKEN_EXPIRED`.
2. **Clock Skew:** A maximum tolerance of 60 seconds is permitted via `hyrrapp.jwt.clock-skew-seconds` to absorb NTP jitter across container runtimes.

### 2.3 Subject & Mandatory Claims Verification
1. **Subject Claim:** Mandatory. Tokens missing a `sub` claim or containing a blank string are rejected with HTTP 401 `MISSING_SUBJECT`.
2. **User Identity Claim (`userId`):** Parsed as numeric ID. Used for audit logging and downstream caller identification.
3. **Authority Claim (`role` / `roles`):** Extracted and matched against the route's `rolesAllowed`.

---

## 3. Public vs. Protected Route Enforcement

### 3.1 Protected Routes (`route.isAuthRequired() == true`)
1. **Bearer Token Mandatory:** The request must contain an `Authorization` header matching the pattern `Bearer <token>`.
2. **Missing Token:** Returns HTTP 401 `GATEWAY_UNAUTHORIZED` with message: `"Authentication required: Missing or empty Authorization Bearer token"`.
3. **Invalid Token:** Returns HTTP 401 `GATEWAY_UNAUTHORIZED` with descriptive message (e.g. `"JWT signature verification failed"`, `"JWT token has expired"`).
4. **Role Evaluation:**
   - If `route.getRolesAllowed()` is non-empty, the user's role must match at least one allowed authority (case-insensitive).
   - If unauthorized, returns HTTP 403 `GATEWAY_FORBIDDEN` with message: `"Access denied: insufficient authority for route: <routeId>"`.

### 3.2 Public Routes (`route.isAuthRequired() == false`)
1. **Permitted Routes:**
   - `/api/auth/**` (Login, registration, password recovery)
   - `/api/profile/**` and `/api/v1/profile/**` (Public member profiles)
   - `/api/v1/search/**` (Public search and discoverability)
   - `/actuator/health/**` (Liveness and readiness health probes)
2. **Optional Authentication:**
   - If an `Authorization: Bearer <token>` header is present, it is validated and the user principal is extracted without blocking unauthenticated requests.
   - If no token is provided, the request is forwarded cleanly.

---

## 4. Security Audit & Logging Safeguards

1. **Zero Token Leakage:** Raw JWT tokens, signing secrets, and decoded cryptographic signatures are NEVER logged at `INFO`, `WARN`, or `ERROR` levels.
2. **Audit Telemetry:** Authentication failures log the request URI, remote IP, correlation ID, and failure reason (e.g. `TOKEN_EXPIRED`, `INVALID_SIGNATURE`) without sensitive payloads.
