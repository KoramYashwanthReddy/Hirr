# Module 24 — Security, Authentication, and Multi-Tenant Isolation

## 1. Security Threat Model & Defense-in-Depth

Background scheduling and job triggering operate at the core of an enterprise recruitment platform. Unauthorized access to background scheduling could allow malicious actors to:
1. Schedule unauthorized bulk email or SMS broadcasts (Spam/Phishing abuse).
2. Cancel critical recruitment workflows or interviews across companies.
3. Access cross-tenant candidate schedules or sensitive interview metadata.
4. Starve the worker queue by flooding malicious jobs (Denial of Service).

To mitigate these threats, Module 24 implements a strict **defense-in-depth architecture** separating administrative user traffic from internal service-to-service communication, backed by strict multi-tenant boundaries.

---

## 2. Dual-Layer API Access Control Architecture

```mermaid
flowchart TD
    subgraph ExternalClients["Clients & Gateways"]
        AdminUser["Super Admin User (Browser)"]
        InternalSvc["hyrrapp-interview-service (Internal Pod)"]
        UnauthorizedClient["External Attacker"]
    end

    subgraph SecurityFilters["Spring Security Filter Chain"]
        JwtFilter["JwtAuthenticationFilter\n(Bearer Token Validation)"]
        InternalFilter["InternalNotificationAuthFilter\n(Header & Secret Verification)"]
    end

    subgraph Controllers["API Controllers"]
        AdminController["AdminBackgroundJobController\n(/api/v1/admin/background-jobs/**)"]
        InternalController["InternalBackgroundJobController\n(/internal/v1/background-jobs/**)"]
    end

    AdminUser -->|Bearer JWT (ROLE_SUPERADMIN)| JwtFilter
    JwtFilter -->|Authenticated as SUPERADMIN| AdminController

    InternalSvc -->|X-Internal-Service-Key\nX-Caller-Service: interview-service| InternalFilter
    InternalFilter -->|Authenticated as Internal Service| InternalController

    UnauthorizedClient -->|Missing Key / Non-Admin JWT| JwtFilter
    UnauthorizedClient -->|Direct /internal request| InternalFilter
    JwtFilter -.->|403 Forbidden| UnauthorizedClient
    InternalFilter -.->|403 Forbidden / 401 Unauthorized| UnauthorizedClient
```

---

## 3. Administrative API Security (`AdminBackgroundJobController`)

### 3.1 Endpoint Protection
Administrative APIs (`/api/admin/background-jobs/**` and `/api/v1/admin/background-jobs/**`) are restricted exclusively to authenticated users possessing the `ROLE_SUPERADMIN` authority.

```java
@PreAuthorize("hasRole('SUPERADMIN')")
@RestController
@RequestMapping({"/api/admin/background-jobs", "/api/v1/admin/background-jobs"})
public class AdminBackgroundJobController {
    // Endpoints for queue inspection, statistics, manual sweep, and emergency recovery
}
```

### 3.2 Role Normalization Convention
The JWT token evaluator parses claims into a `NotificationPrincipal`. In HirrApp, roles are normalized such that passing role `"SUPERADMIN"` in the JWT claim maps to `ROLE_SUPERADMIN` in Spring Security's `SecurityContext`. Any user lacking this exact authority (such as candidates, recruiters, or tenant admins) is rejected with HTTP 403 Forbidden.

---

## 4. Internal Microservice Authentication (`InternalBackgroundJobController`)

### 4.1 Filter-Level Secret and Caller Validation
Upstream microservices (such as `hyrrapp-interview-service` and `hyrrapp-application-service`) invoke the background job scheduler via internal paths:
- `/internal/background-jobs/**`
- `/internal/v1/background-jobs/**`

These endpoints are guarded by `InternalNotificationAuthFilter`. To gain access, callers must supply two mandatory HTTP headers:
1. `X-Internal-Service-Key`: A high-entropy shared secret (minimum 32 characters), configured via `app.internal.service-key` or environment variables.
2. `X-Caller-Service`: A validated caller identifier matching the approved internal microservices whitelist:
   - `interview-service`
   - `application-service`
   - `auth-service`
   - `candidate-service`
   - `hyrrapp-interview-service`
   - `hyrrapp-application-service`

Requests with invalid keys, missing headers, or unknown caller services are intercepted and rejected with HTTP 403 Forbidden before reaching the controller layer.

---

## 5. Multi-Tenant Data Isolation

### 5.1 Mandatory Tenant Scope
HirrApp operates as a multi-tenant platform. Every background job record in `scheduled_jobs` mandates a non-null `tenant_id`:
```sql
ALTER TABLE scheduled_jobs ADD COLUMN tenant_id VARCHAR(100) NOT NULL;
CREATE INDEX idx_scheduled_jobs_tenant_status ON scheduled_jobs(tenant_id, status);
```

### 5.2 Tenant-Scoped Operations
All business entity lookups and bulk operations are constrained by tenant:
- **Entity Cancellation**: When cancelling by target entity (`cancelByEntity`), the query strictly requires both `targetEntityId` and `tenantId`. A request from Tenant A cannot cancel jobs belonging to Tenant B, even if entity IDs collide.
- **Suppression and Consent Scoping**: Suppression entries and consent preferences are partitioned by `tenant_id`, ensuring one company's opt-out policies never spill over into another organization.
- **Administrative Cross-Tenant Views**: Only Super Administrators accessing the global control center have permission to view aggregated metrics across tenants. Regular tenant users cannot query background job APIs.

---

## 6. Verification and Test Evidence

In `Module24BackgroundJobSchedulingAndRecoveryTest.java`:
- **Scenario 13 (`testInternalJobSchedulingEndpointSecurity`)**:
  - Verifies that requests without the `X-Internal-Service-Key` header receive HTTP 403 Forbidden.
  - Verifies that requests with the valid key and caller header succeed (HTTP 200/201).
- **Scenario 14 (`testAdminBackgroundJobControllerAuthorization`)**:
  - Verifies that anonymous requests and regular non-admin JWTs receive HTTP 403 Forbidden.
  - Verifies that a valid Super Admin JWT grants access to job inspection and operational controls.
- **Scenario 10 (`testJobCancellationByEntity`)**:
  - Verifies that entity-level cancellations strictly enforce tenant isolation.

