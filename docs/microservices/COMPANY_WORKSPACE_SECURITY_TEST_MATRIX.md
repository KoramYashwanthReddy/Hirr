# COMPANY & WORKSPACE SECURITY & RBAC TEST MATRIX

**Service:** `hyrrapp-company-service`  
**Security Classification:** High (Multi-Tenant Organization Data)  

---

## 1. Role-Based Access Control (RBAC) Permissions Matrix

| Operation | COMPANY_OWNER | COMPANY_ADMIN | RECRUITER | HIRING_MANAGER | INTERVIEWER | Non-Member / Cross-Tenant |
|:---|:---:|:---:|:---:|:---:|:---:|:---:|
| **Create Company** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW (Generates new tenant) |
| **View Company Profile** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY (403) |
| **Update Company Profile** | ALLOW | ALLOW | DENY (403) | DENY (403) | DENY (403) | DENY (403) |
| **Transfer Ownership** | ALLOW | DENY (403) | DENY (403) | DENY (403) | DENY (403) | DENY (403) |
| **Create Workspace** | ALLOW | ALLOW | DENY (403) | DENY (403) | DENY (403) | DENY (403) |
| **View Workspaces** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY (403) |
| **Invite Member** | ALLOW | ALLOW | DENY (403) | DENY (403) | DENY (403) | DENY (403) |
| **List Members** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | DENY (403) |
| **Assign Workspace Member**| ALLOW | ALLOW | DENY (403) | DENY (403) | DENY (403) | DENY (403) |
| **Accept Invitation** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW (Token owner) |
| **Internal S2S Validation**| DENY (User JWT) | DENY (User JWT) | DENY (User JWT) | DENY (User JWT) | DENY (User JWT) | ALLOW (HMAC + Allowlist) |

---

## 2. Negative Security & Penetration Scenarios

| Test Case ID | Attack / Failure Scenario | Tested Behavior | Expected Outcome | Verification Status |
|:---|:---|:---|:---|:---:|
| **SEC-01** | Cross-Tenant Read Attempt | Member of Company A attempts `GET /api/v1/company/{companyB}` | Blocked by `CompanyAccessGuard`; HTTP 403 Forbidden | **PASS** |
| **SEC-02** | Cross-Tenant Update Attempt | Member of Company A attempts `PUT /api/v1/company/{companyB}` | Blocked by `CompanyAccessGuard`; HTTP 403 Forbidden | **PASS** |
| **SEC-03** | Privilege Escalation (Profile Edit) | Recruiter in Company A attempts `PUT /api/v1/company/{companyA}` | Rejected; requires `COMPANY_OWNER` or `COMPANY_ADMIN`; HTTP 403 Forbidden | **PASS** |
| **SEC-04** | Privilege Escalation (Ownership) | Admin in Company A attempts `POST /api/company/{companyA}/transfer-ownership` | Rejected; requires `COMPANY_OWNER`; HTTP 403 Forbidden | **PASS** |
| **SEC-05** | Unauthorized Workspace Creation | Recruiter in Company A attempts `POST /api/v1/workspaces` | Rejected; requires Admin/Owner; HTTP 403 Forbidden | **PASS** |
| **SEC-06** | Spoofed Internal Header | External attacker sends `X-Internal-Service-Key` through Gateway | Stripped by `GatewayHeaderSanitizationFilter`; rejected | **PASS** |
| **SEC-07** | Invalid S2S HMAC Key | Internal service calls `/internal/v1/company/**` with incorrect key | Rejected by `InternalCompanyAuthFilter`; HTTP 401 Unauthorized | **PASS** |
| **SEC-08** | Unauthorized S2S Caller | Internal caller with valid key but unlisted `X-Caller-Service: rogue-svc` | Rejected by caller allowlist; HTTP 403 Forbidden | **PASS** |
| **SEC-09** | Invitation Token Brute-Force | Attacker attempts to guess invitation raw tokens | Token is hashed with SHA-256 before DB lookup; nonces are 32 bytes (256-bit entropy) | **PASS** |
| **SEC-10** | Expired Invitation Replay | User submits token after `expiresAt` has elapsed | Rejected; HTTP 400 Bad Request ("Invitation has expired") | **PASS** |
| **SEC-11** | Duplicate Domain Registration | User registers company with domain already owned by another tenant | Blocked by uniqueness guard; HTTP 409 Conflict | **PASS** |
| **SEC-12** | Database Port Bypass | Rogue test or connection attempts direct TCP connect to port 5432 | Strict test profile enforcement; blocked; H2 in-memory isolated | **PASS** |
