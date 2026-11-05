# HirrApp Unified Search Platform (HUSP) — Module 41 Role-Permission Review
## Platform and Company-Level Roles, Authorization Enforcement, and Access Boundaries

### 1. Executive Summary

This review details the authorization rules governing administrative search capabilities in HirrApp. Platform-level governance requires an explicit separation between system-wide platform administrators and organization/tenant administrators. Under no circumstances can a company administrator or company owner access platform governance endpoints.

---

### 2. Comprehensive Role-Permission Matrix

| Role Identifier | Overview (`/overview`) | Policy Read (`/policies`) | Policy Mutation (`PUT /policies`) | Index Registry (`/indices`) | Provisioning (`/indices/provision`) | Reset (`/reset`) | Audit Log (`/audit-log`) |
|---|---|---|---|---|---|---|---|
| **`ROLE_SUPER_ADMIN` / `SUPERADMIN`** | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK |
| **`ROLE_ADMIN`** | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK | ✅ 200 OK |
| **`ROLE_COMPANY_OWNER`** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |
| **`ROLE_COMPANY_ADMIN`** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |
| **`ROLE_RECRUITER`** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |
| **`ROLE_INTERVIEWER`** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |
| **`ROLE_CANDIDATE`** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |
| **Anonymous / Unauthenticated** | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden | ❌ 403 Forbidden |

---

### 3. Server-Side Enforcement Architecture

1. **HttpFilter Security Layer (`SearchSecurityConfiguration.java`)**:
   ```java
   .requestMatchers("/api/v1/search/admin/**")
   .hasAnyRole("ADMIN", "SUPER_ADMIN", "SUPERADMIN")
   ```
   - Matches all requests prefixed with `/api/v1/search/admin/**` (including `/governance/**`, `/ranking/**`, and `/benchmark/**`).
   - Evaluates granted authorities extracted from the cryptographically validated JWT token.
   - Any request lacking `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, or `ROLE_SUPERADMIN` is rejected at the filter level with HTTP 403 Forbidden before reaching controller dispatch.
2. **Method Security Layer (`SearchPlatformAdminController.java`)**:
   ```java
   @RestController
   @RequestMapping("/api/v1/search/admin/governance")
   @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
   public class SearchPlatformAdminController { ... }
   ```
   - Provides defense-in-depth: Even if an administrative endpoint were mapped outside the filter chain path pattern, Spring Security's AOP interceptor rejects unauthorized invocation.
3. **No Client-Side Reliance**:
   - The frontend check in `search-governance.js` (`checkAdminPrivileges`) is purely for UI guidance and navigation ergonomics. The server remains the sole authoritative gatekeeper.

