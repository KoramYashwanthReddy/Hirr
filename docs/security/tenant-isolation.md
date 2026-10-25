# Multi-Tenant Isolation & Authorization Boundaries

## 1. Multi-Tenancy Architecture

HirrApp serves multi-tenant organizations (employers, recruitment agencies, and candidates) within a shared compute infrastructure. Multi-tenancy is enforced through **defense-in-depth isolation**:

1. **Ingress Token Validation**: User JWT access tokens carry `companyId`, `role`, and permissions.
2. **Gateway Perimeter Sanitization**: The Edge Gateway strips any caller-injected `X-Tenant-Id` headers from external requests to prevent header spoofing.
3. **Service Boundary Authorization**: Downstream services (Billing, Notifications, Applications) validate caller tenant context against target entity ownership.

---

## 2. Service Boundary Isolation Enforcements

### Billing Service Boundary
* Subscription queries (`/api/v1/billing/subscription?companyId=...`) assert:
  ```java
  if (callerTenant != null && !callerTenant.trim().isEmpty()) {
      if (!callerTenant.equals(String.valueOf(targetCompanyId))) {
          log.warn("Cross-tenant access attempt blocked: callerTenant={}, targetCompanyId={}", callerTenant, targetCompanyId);
          return ResponseEntity.status(HttpStatus.FORBIDDEN)
              .body(ApiResponse.error("FORBIDDEN", "Cross-tenant access attempt blocked"));
      }
  }
  ```
* Any mismatch yields HTTP `403 Forbidden` (`FORBIDDEN`).

### Notification Service Boundary
* Notification event queries filter strictly by authenticated recipient identity (`recipientEmail` or `companyId`), preventing any cross-tenant event leakage.
