# API Security Contract & Identity Propagation Specification
## Zero-Trust Security Architecture, Token Validation, Header Propagation, and Tenant Isolation

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-SECURITY  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Security Architecture Overview

HirrApp implements a **Zero-Trust Defense-in-Depth** security model across all client-to-service and service-to-service communication paths:

```mermaid
flowchart LR
    Client[Browser / Mobile Client] -->|1. Bearer JWT over HTTPS| GW[hyrrapp-gateway]
    
    subgraph Gateway Trust Boundary
        GW -->|2. Strip Untrusted Headers| F1[Header Sanitizer Filter]
        F1 -->|3. Validate JWT & Role| F2[Security Filter]
        F2 -->|4. Inject Verified Headers| F3[Header Injector]
    end
    
    F3 -->|5. Forward with X-Auth-User-Id & X-Internal-Key| Core[Target Microservice]
    Core -->|6. OpenFeign /internal/v1/* with Internal Secret| Downstream[Internal Service]
```

---

## 2. External API Security (Gateway Ingress)

### 2.1 Public vs Authenticated Routes
- **Public Endpoints (No JWT Required):**
  - Registration & Login: `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/2fa/verify`
  - Public Job Board: `GET /api/jobs`, `GET /api/jobs/{id}`, `GET /api/jobs/{id}/application-form`
  - Plan Catalog: `GET /api/billing/plans`
  - Public Company Profile: `GET /api/company/{id}`
  - Webhooks: `/api/billing/webhook/stripe` (verified via provider cryptographic signature)
- **Authenticated Endpoints (Bearer JWT Required):**
  - All other routes under `/api/*` require an active, valid Bearer token in the `Authorization` header.

### 2.2 JWT Structure & Claims Specification
Tokens issued by `hyrrapp-identity-service` adhere to standard JWT specifications signed with asymmetric keys (RS256):
```json
{
  "iss": "hyrrapp-identity-service",
  "sub": "1055",
  "email": "sarah.recruiter@techcorp.com",
  "role": "RECRUITER",
  "companyId": 402,
  "iat": 1735689600,
  "exp": 1735693200
}
```

---

## 3. Internal Service Security & Header Propagation Invariants

### 3.1 Untrusted Header Stripping
Clients can maliciously attempt to forge identity headers. `hyrrapp-gateway` strictly strips the following headers from all incoming HTTP requests before routing:
- `X-Auth-*`
- `X-Internal-*`
- `X-User-*`

### 3.2 Gateway Verified Identity Injection
After successful JWT verification, the gateway injects trusted, authenticated context headers into downstream requests:

| Injected Header | Data Type | Example Value | Description |
|---|---|---|---|
| `X-Auth-User-Id` | `Long` | `1055` | Verified database ID of the authenticated user. |
| `X-Auth-User-Email` | `String` | `sarah@techcorp.com` | Authenticated account email address. |
| `X-Auth-User-Role` | `String` | `RECRUITER` | Normalized platform role (`ADMIN`, `RECRUITER`, `CANDIDATE`, etc.). |
| `X-Auth-Company-Id` | `Long` | `402` | Active company context (null if general job seeker). |
| `X-Correlation-Id` | `UUID` | `c72b819f-7a2e-4e92...` | End-to-end distributed tracing correlation ID. |

Downstream microservices **trust these headers unconditionally** and never query the Identity database on individual API calls to re-authenticate users.

### 3.3 Internal Service Authentication (`/internal/v1/*`)
Internal synchronous endpoints (`/internal/v1/*`) are inaccessible from the public internet. They require:
1. **Network Layer:** Restricted to the internal Docker/Kubernetes cluster network.
2. **Application Layer:** Validated against a shared internal secret key header:
   ```http
   X-Internal-Service-Key: ${INTERNAL_SERVICE_KEY}
   ```
   Requests missing this header or presenting an invalid secret are rejected immediately with HTTP `403 Forbidden`.

---

## 4. Tenant & Company Isolation

1. **Company Authorization Gate:** When a recruiter or hiring manager performs operations on company resources (`/api/company/{companyId}/*` or `/api/recruiter/*`), the target service verifies:
   $$\text{request.companyId} == \text{header.X-Auth-Company-Id} \quad \lor \quad \text{header.X-Auth-User-Role} \in \{\text{'ADMIN'}, \text{'SUPER\_ADMIN'}\}$$
2. **Data Query Scoping:** Every SQL query in multi-tenant tables (`job_postings`, `company_members`, `job_forms`) must explicitly include `WHERE company_id = :companyId`.

---

## 5. Sensitive Data Protection & Redaction Standards

1. **Passwords & Secrets:** Bcrypt/Argon2 password hashes, API secrets, and JWT private keys must NEVER appear in API responses, event payloads, or server log files.
2. **Log Redaction:** All HTTP logging interceptors automatically mask sensitive fields matching:
   `["password", "secret", "token", "cvv", "creditCard", "ssn", "authorization"]`.
3. **Candidate Resumes & PII:** Resume documents are stored in private object storage (S3/MinIO); APIs expose time-limited pre-signed URLs (TTL = 15 minutes) rather than streaming raw byte blobs through gateway memory.
