# HirrApp — Module 06 Deliverable 7: Security & Tenant Isolation Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 7 — Security & Tenant Isolation Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** DevSecOps Lead, Application Security Architect
- **Status:** APPROVED / CANONICAL SECURITY ARCHITECTURE

### Executive Overview
This document specifies the authentication, authorization, service-to-service identity, and multi-tenant isolation controls governing HirrApp's microservices architecture. 

**Core Security Mandate:** 
Microservices decomposition must **never weaken existing security boundaries**. Services must never trust client-supplied tenant identifiers blindly. Every incoming request must establish verified tenant context, enforce method-level role authorizations, and isolate database queries using row-level or schema-level `company_id` enforcement.

---

## 2. Authentication & Identity Propagation Architecture

```mermaid
graph TD
    Client[Web Browser / Mobile App] -->|1. Bearer JWT Token| Gateway[API Gateway / Edge Filter]
    
    subgraph Gateway Security Boundary
        Gateway -->|2. Validate JWT Signature & Expiration| JWTValidator[JJWT HS512 / RSA Validator]
        JWTValidator -->|3. Check Revocation| RedisBlocklist[(Redis Token Blocklist)]
        Gateway -->|4. Resolve Authoritative Tenant Context| TenantResolver[CompanyAccessPolicyService]
    end

    subgraph Internal Network (Private VPC / Subnet)
        Gateway -->|5. Forward Request + Signed Internal JWT| ServiceCore[Core Recruitment Monolith]
        Gateway -->|5. Forward Request + Signed Internal JWT| ServiceOffer[Offer Management Service]
        Gateway -->|5. Forward Request + Signed Internal JWT| ServiceAnalytics[Analytics Service]
    end

    subgraph Service-Level Enforcement
        ServiceCore -->|6. Enforce @PreAuthorize & Row-Level company_id| CoreDB[(PostgreSQL)]
        ServiceOffer -->|6. Enforce Method Authorization| OfferDB[(PostgreSQL)]
    end
```

---

## 3. Strict Tenant Context Validation Rules

1. **Anti-Spoofing Rule:** Services must **NEVER** accept an unverified header such as `X-Tenant-ID: 99` from an untrusted client. 
2. **Authoritative Resolution:** The API Gateway resolves the active tenant ID from the authenticated user's verified company memberships in the JWT claims. The gateway then signs an internal token or strips external headers to prevent client-side injection.
3. **Database Query Scoping:** Every SQL query executed within a tenant context must explicitly bind `WHERE company_id = :activeCompanyId`. Cross-tenant data leaks are treated as Sev-1 security vulnerabilities.
4. **Inter-Service Propagation:** When Service A calls Service B synchronously, it passes the original user context in an internal HMAC-signed token, preserving the caller's audit identity and tenant boundaries.

---

## 4. Role Hierarchy & Granular Endpoint Protection

HirrApp enforces a strict role hierarchy across all recruitment endpoints:

```
ROLE_SUPER_ADMIN
  └── ROLE_ADMIN
        └── ROLE_COMPANY_OWNER
              └── ROLE_COMPANY_ADMIN
                    ├── ROLE_RECRUITER
                    ├── ROLE_HIRING_MANAGER
                    └── ROLE_INTERVIEWER
```

### Granular Capability-Based Entitlements
In addition to role checks, sensitive operations require explicit capability validation via `CompanyAccessPolicyService`:
- `CAN_CREATE_OFFER`: `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, `ROLE_RECRUITER`
- `CAN_APPROVE_COMPENSATION`: `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, `ROLE_HIRING_MANAGER`
- `CAN_VIEW_BLIND_PII`: Restricted until scorecard submission is locked (REC-006)
- `CAN_SUBMIT_SCORECARD`: Restricted to assigned interviewer in `interview_panelists`

---

## 5. Service-to-Service Authentication & Internal Security

1. **Private Subnet Isolation:** Extracted microservices execute in a private virtual network. No microservice ports (e.g. 8081, 8082, 8083) are exposed to the public Internet; all ingress traffic passes through the API Gateway.
2. **Mutual Service Authentication (Internal JWTs):** Inter-service REST calls include an internal service-to-service JWT signed with a private secret (`JWT_INTERNAL_SERVICE_SECRET`), asserting the caller's service identity (e.g. `iss: service-recruitment-core`).
3. **Least-Privilege Database Roles:** Each extracted service receives dedicated PostgreSQL database credentials with permissions restricted exclusively to its own schema (e.g. `GRANT ALL ON SCHEMA offers TO hyrrapp_offers_user;`). Cross-schema writes are denied at the database engine level.

---

## 6. Security Risks & Acceptance Criteria

| Security Risk ID | Threat Scenario | Mitigation Architecture | Verification Criterion |
| :--- | :--- | :--- | :--- |
| **SEC-RISK-001** | Client injects foreign `companyId` header to access rival tenant data (IDOR). | Gateway strips untrusted headers and enforces JWT claim validation. | Penetration test attempting header injection returns HTTP 403. |
| **SEC-RISK-002** | Interviewer views peer scorecards before submitting their own evaluation. | Blinding filter masks peer evaluations until `is_locked = TRUE` (REC-006). | Automated test asserts 403/masked payload for peer evaluation queries. |
| **SEC-RISK-003** | Compromised microservice accesses entire monolithic database. | Dedicated least-privilege PostgreSQL users per service schema. | SQL assertion verifying `hyrrapp_offers_user` cannot query `users` table. |
| **SEC-RISK-004** | Plaintext compensation figures exposed in common event topics. | Compensation data masked in broadcast events; stored in restricted private topics. | Event log audit asserting zero plaintext salaries in public event topics. |

