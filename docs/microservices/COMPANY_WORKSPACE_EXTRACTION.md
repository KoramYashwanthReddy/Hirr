# MODULE 30 — COMPANY & WORKSPACE SERVICE EXTRACTION

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** G — Company, Jobs & Applications  
**Module:** 30 of 50  
**Status:** PASS — Complete & Verified  
**Date:** 2026-10-24  

---

## 1. Executive Overview

Module 30 executes the production-grade extraction of the **Company & Workspace Service** (`hyrrapp-company-service`) from HirrApp's modular monolith into an independently buildable, runnable, and deployable Spring Boot 4.1.1 microservice.

Prior to Module 30:
1. The company domain in the monolith (`com.hyrrapp.modules.company`) suffered from persistence coupling: `CompanyMember` held a direct `@ManyToOne User user` association, creating an unsevered dependency on the monolith User/Identity entity.
2. In `CompanyManagementController`, unused injections of `JobPostingRepository`, `JobApplicationRepository`, and `InterviewRepository` breached domain boundaries.
3. The platform lacked a dedicated, first-class `workspaces` model, conflating the legal company entity with departmental recruiting units.
4. Membership and invitation security relied on raw tokens without cryptographic hashing.

Module 30 resolves these limitations comprehensively:
- **Independent Maven Artifact:** `services/hyrrapp-company-service` running on dedicated port **8086** with clean dependency boundaries.
- **Strict Data Ownership:** Sole authoritative writer for `companies`, `workspaces`, `company_members`, `workspace_members`, `company_invitations`, and `company_audit_events`.
- **Zero Cross-Domain Persistence Coupling:** All external entities (users, jobs) are referenced purely via scalar identifiers (`Long userId`, `Long companyId`, `Long workspaceId`).
- **First-Class Multi-Tenant Workspaces:** Added `workspaces` and `workspace_members` with automatic default workspace provisioning upon company registration.
- **Cryptographic Invitation Security:** Members are invited with SHA-256 token hashing and 7-day expiration.
- **Enterprise Multi-Tenant RBAC:** Strict enforcement of `CompanyRole` (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) and `WorkspaceRole` (`WORKSPACE_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `MEMBER`).
- **Internal S2S Contract:** Secure endpoints under `/internal/v1/company/**` protected by HMAC-SHA256 headers and caller allowlisting.
- **Reversible Gateway Cutover:** Integrated `cutoverCompany` feature flag in `GatewayProperties` and `GatewayRouteRegistry` for zero-downtime routing and rollback.
- **Database Isolation:** Tested against an isolated in-memory H2 database; **PostgreSQL port 5432 was strictly protected and never accessed.**

---

## 2. Extraction Inventory & Comparison

| Aspect | Monolith Implementation (`careertrack-backend`) | Extracted Service (`hyrrapp-company-service`) |
|:---|:---|:---|
| **Service Identity** | Sub-package `com.hyrrapp.modules.company` in monolith | Standalone Maven module `services/hyrrapp-company-service` |
| **Port** | Shared 8080 | Dedicated 8086 (`COMPANY_SERVICE_PORT`) |
| **Entity Coupling** | `CompanyMember` -> `@ManyToOne User user` | `CompanyMember` -> scalar `Long userId` |
| **Controller Coupling**| Injected `JobPostingRepository`, `JobApplicationRepository`, `InterviewRepository` | Zero cross-domain repository injections; strict domain isolation |
| **Workspace Model** | Implicit / non-existent | First-class `Workspace` and `WorkspaceMember` entities |
| **Default Workspace** | Not modeled | Auto-provisioned "Default Workspace" upon company creation |
| **Invitations** | Rudimentary / unhashed tokens | Cryptographically secure SHA-256 token hashing with expiration |
| **Ownership Transfer**| Ad-hoc or manual DB updates | Atomic transaction transferring owner role with full audit event |
| **S2S Validation** | Direct in-memory repository calls | REST `/internal/v1/company/**` with HMAC authentication |
| **Gateway Routing** | Monolith core routes `/api/company/**` | Dual-route compatibility with dynamic cutover flag `cutoverCompany` |

---

## 3. Key Architectural Components

### 3.1 Domain Model
- `Company`: Represents the legal organization, company profile, domain, verification status, and lifecycle state (`ACTIVE`, `SUSPENDED`, `DEACTIVATED`).
- `Workspace`: Represents departmental hiring partitions (e.g. "Engineering", "Sales", or "Default Workspace") with slug uniqueness per company and lifecycle state (`ACTIVE`, `SUSPENDED`, `ARCHIVED`).
- `CompanyMember`: Maps a `userId` to a `companyId` with an authoritative `CompanyRole`.
- `WorkspaceMember`: Maps a `userId` to a `workspaceId` with a `WorkspaceRole`.
- `CompanyInvitation`: Tracks invitations sent by company administrators, storing `tokenHash`, `expiresAt`, `role`, and `status`.
- `CompanyAuditEvent`: Immutable audit trail recording administrative actions (`COMPANY_CREATED`, `WORKSPACE_CREATED`, `OWNERSHIP_TRANSFERRED`, `MEMBER_INVITED`, `MEMBER_ASSIGNED`).

### 3.2 Security and Multi-Tenant RBAC Guard
All mutation and query operations pass through `CompanyAccessGuard`:
- Confirms the calling user is an active member of the target company.
- Verifies the user possesses one of the required roles for the requested operation.
- Rejects cross-tenant access attempts immediately with HTTP 403 Forbidden.
- Prevents non-owners from transferring company ownership or performing destructive configuration.

### 3.3 S2S HMAC Authentication
Internal endpoints (`/internal/v1/company/**`) are secured by `InternalCompanyAuthFilter`:
- Requires `X-Internal-Service-Key` matching the configured shared secret.
- Validates `X-Caller-Service` against an explicit allowlist (`identity`, `jobs`, `applications`, `billing`, `notification`, `gateway`, `monolith`).
- Strips any caller-forged internal authentication headers at the Gateway boundary.

---

## 4. Verification Summary

- **Service Test Suite:** `services/hyrrapp-company-service/src/test/java/com/hyrrapp/company/Module30CompanyServiceExtractionTest.java`
  - 10/10 tests **PASS** (10.51s execution time).
  - Validates company creation, default workspace auto-provisioning, duplicate domain rejection, multi-tenant isolation, RBAC enforcement, ownership transfer, invitation lifecycle, workspace lifecycle, internal S2S HMAC authentication, and zero JPA persistence coupling.
- **Monolith Regression Suite:** Monolith test suites (36/36 tests in Module 25 & 26) execute cleanly with zero failures.
- **Port 5432 Invariant:** PostgreSQL port 5432 was strictly guarded and never contacted.
