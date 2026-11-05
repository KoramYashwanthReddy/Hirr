# Module 10 — Security Remediation Backlog

## 1. Resolved Security Items in Module 10

### REM-09-01: Gateway Edge JWT Authentication Enforcement (RESOLVED)
* **Component:** [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java) & [`GatewayJwtValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayJwtValidator.java)
* **Resolution:** Implemented perimeter cryptographic signature and expiration validation. Protected routes require a valid Bearer token; unauthenticated requests are rejected with HTTP 401 `GATEWAY_UNAUTHORIZED`.
* **Status:** **CLOSED (Module 10)**.

### REM-09-02: Gateway Edge Role-Based Access Control Enforcement (RESOLVED)
* **Component:** [`GatewayDispatcherController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java)
* **Resolution:** Route-level `rolesAllowed` metadata is evaluated against verified JWT claims at step 4 of dispatching. Unauthorized users receive HTTP 403 `GATEWAY_FORBIDDEN`.
* **Status:** **CLOSED (Module 10)**.

### REM-10-01: Inbound Identity Header Spoofing Prevention (RESOLVED)
* **Component:** [`SanitizedHeaderHttpServletRequestWrapper.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/SanitizedHeaderHttpServletRequestWrapper.java)
* **Resolution:** Expanded untrusted header set to purge `x-authenticated-user`, `x-user-role`, `x-workspace-id`, and `x-auth-subject` from incoming client requests.
* **Status:** **CLOSED (Module 10)**.

---

## 2. Forward Remediation Register for Future Modules

### REM-10-02: Cryptographic Service-to-Service mTLS or Asymmetric Token Exchange
* **Severity:** Medium
* **Target Module:** Module 11 — Internal Service Authentication & Identity Trust
* **Risk Context:** Currently, internal service calls rely on a shared symmetric secret (`X-Internal-Service-Key`). In high-density or multi-host production Kubernetes clusters, mutual TLS (mTLS) or short-lived asymmetric SPIFFE/OAuth2 internal tokens provide stronger per-service identity guarantees.
* **Recommended Action:** Implement asymmetric internal service tokens or mTLS in Module 11.
* **Acceptance Criteria:** Each microservice verifies caller identity via distinct public keys or mTLS certificates without relying on a single shared symmetric key.

### REM-10-03: Real-Time Token Revocation (Blacklist) Integration
* **Severity:** Medium
* **Target Module:** Module 14 — Profile Service Event Publishing & Centralized Session Management
* **Risk Context:** Currently, JWT tokens remain valid until expiration unless revoked via session logout endpoints in Redis.
* **Recommended Action:** Connect the gateway JWT validator to Redis token revocation blacklist via Bloom Filter or cache check for instant logout propagation.
* **Acceptance Criteria:** Revoked tokens return HTTP 401 even before their nominal expiration time.
