# IDENTITY & PROFILE INTEGRATION ARCHITECTURE

**Document:** HirrApp Identity & Profile Integration Architecture
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Certified

---

## 1. System Topology & Responsibilities

The integration establishes three primary components operating with strict separation of concerns:

### 1.1 API Gateway (`hyrrapp-gateway`, Port 8080)
- **Role:** Perimeter entry point for all browser and external client requests.
- **Responsibilities:**
  - Ingress request validation and rate limiting.
  - Untrusted internal header stripping (`X-Internal-Service-Key`, `X-Caller-Service`, `X-Tenant-ID`).
  - Perimeter rejection (HTTP 403) for external calls targeting `/internal/**`.
  - Reversible route dispatching based on cutover properties (`cutoverIdentity`, `cutoverProfile`).

### 1.2 Identity Service (`hyrrapp-identity-service`, Port 8084)
- **Role:** Authoritative writer for user authentication, security credentials, and identity lifecycle.
- **Responsibilities:**
  - User registration (`POST /api/auth/register`, `POST /api/v1/identity/register`).
  - User authentication & token issuance (`POST /api/auth/login`, `POST /api/v1/identity/login`).
  - Token refresh and replay detection (`POST /api/auth/refresh`, `POST /api/v1/identity/refresh`).
  - Password reset lifecycle (`POST /api/auth/reset-password`).
  - Internal identity lookups (`GET /internal/v1/identity/users/{userId}`).
  - Asynchronous profile initialization trigger via `ProfileProvisioningClient`.

### 1.3 Profile Service (`hyrrapp-profile-service`, Port 8085)
- **Role:** Authoritative writer for professional profiles and candidate career records.
- **Responsibilities:**
  - Candidate profile CRUD (`GET /api/profile/me`, `PUT /api/profile`, `GET /api/v1/profile/me`).
  - Professional experiences, education, skills, and career preferences CRUD.
  - Profile completeness scoring engine (0-100%).
  - Candidate privacy and public visibility enforcement.
  - Internal provisioning endpoint (`POST /internal/v1/profile/users/{userId}/init`).

---

## 2. Request Flows & Sequence Diagrams

### 2.1 User Registration & Resilient Provisioning Flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as Browser / Candidate
    participant GW as API Gateway (8080)
    participant ID as Identity Service (8084)
    participant PR as Profile Service (8085)
    
    Client->>GW: POST /api/auth/register {email, password, firstName, lastName}
    GW->>GW: Header Sanitization (strip X-Internal-*)
    GW->>ID: Dispatch POST /api/auth/register
    ID->>ID: Validate email uniqueness, hash password (BCrypt), persist IdentityUser
    ID->>ID: Generate scalar userId (e.g., 2026)
    
    rect rgb(235, 245, 255)
    Note over ID,PR: S2S Internal Provisioning (Non-blocking)
    ID->>PR: POST /internal/v1/profile/users/2026/init (HMAC Auth)
    alt Profile Service Available
        PR->>PR: Idempotent CandidateProfile Creation (Default Bio & Headline)
        PR-->>ID: HTTP 200 OK {CandidateProfileDto}
    else Profile Service Unreachable / Timeout
        PR--xID: Connection Refused / Timeout
        ID->>ID: Log WARN: Profile provisioning failed, continue registration
    end
    end
    
    ID-->>GW: HTTP 201 Created {AuthResponseDto: token, userId, email}
    GW-->>Client: HTTP 201 Created {AuthResponseDto}
```

### 2.2 Reversible Cutover Routing

```mermaid
sequenceDiagram
    autonumber
    actor Client as Browser Client
    participant GW as Gateway Router
    participant Core as Monolith Core (8080 internal)
    participant ID as Identity Service (8084)
    participant PR as Profile Service (8085)
    
    Note over GW: Baseline State (cutoverIdentity=false, cutoverProfile=false)
    Client->>GW: POST /api/auth/login
    GW->>Core: Forward to monolith /api/auth/login
    
    Note over GW: Cutover Activated (cutoverIdentity=true, cutoverProfile=true)
    Client->>GW: POST /api/auth/login
    GW->>ID: Forward to microservice /api/auth/login
    Client->>GW: GET /api/profile/me
    GW->>PR: Forward to microservice /api/profile/me
    
    Note over GW: Rollback Triggered (cutoverIdentity=false, cutoverProfile=false)
    Client->>GW: POST /api/auth/login
    GW->>Core: Forward back to monolith /api/auth/login
```

---

## 3. Communication Contracts & Security Isolation

1. **Client to Gateway:** Standard HTTPS with Bearer JWT in `Authorization` header.
2. **Gateway to Services:** Forwards Bearer JWT; strips any incoming untrusted headers.
3. **Internal S2S (Identity to Profile):**
   - Header `X-Internal-Service-Key`: Pre-shared secret key.
   - Header `X-Caller-Service`: Verified against caller allowlist (`identity`, `identity-service`).
   - Header `X-Tenant-ID`: Set to `SYSTEM` or caller tenant.
4. **Scalar Linkage:** No JPA cross-service joins. Profile entities store scalar `Long userId`.
