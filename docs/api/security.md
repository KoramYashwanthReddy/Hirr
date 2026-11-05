# API Security & Tenant Isolation Controls

## 1. Authentication
* **Scheme**: Bearer JWT (`Authorization: Bearer <token>`)
* **Signature Algorithm**: HMAC-SHA256 (minimum 256-bit entropy)
* **Token Expiration**: Access tokens expire in 15 minutes; Refresh tokens in 7 days with rotation.

## 2. Role-Based Access Control (RBAC)
* `ROLE_CANDIDATE`: Candidate portal operations (applications, profiles, interviews).
* `ROLE_RECRUITER`: Corporate recruitment operations (job posting, candidate review).
* `ROLE_COMPANY_ADMIN`: Company workspace administration, billing, and team seats.
* `ROLE_SUPERADMIN`: System-wide audit, compliance, taxonomy, and moderation.

## 3. Tenant Boundary Guardrails
All queries must enforce tenant isolation:
`SELECT e FROM Entity e WHERE e.companyId = :companyId`
Cross-tenant access triggers immediate `403 Forbidden` and security audit logging.
