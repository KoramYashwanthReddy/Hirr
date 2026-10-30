# Module 32: Tenant Isolation & Identity Propagation

## 1. Multi-Tenant Threat Model
In an enterprise recruitment platform, tenant data leaks represent catastrophic compliance and privacy violations:
- Recruiter A must never observe candidates, scorecards, or compensation packages belonging to Recruiter B's company.
- External attackers must never be capable of spoofing `X-Tenant-ID` to impersonate an organization.

---

## 2. Ingress Header Sanitization (`GatewayHeaderSanitizationFilter`)
Before an external HTTP request reaches any security or controller handler, `GatewayHeaderSanitizationFilter` wraps the request using `SanitizedHeaderHttpServletRequestWrapper`:

```
External Request
   |
   +--> Contains "X-Tenant-ID: 999" (Attacker Spoof)
   |
   v
[GatewayHeaderSanitizationFilter]
   |
   +--> Strips "X-Tenant-ID", "X-Internal-Service-Key", "X-Caller-Service", "X-User-Roles"
   |
   v
Wrapped HttpServletRequest (No Spoofed Headers)
```

---

## 3. Authoritative Tenant Resolution (`TenantContextFilter`)
1. Tenant identity is resolved from the **authenticated session**:
   - `UserPrincipal` -> `CompanyUser` membership table -> Verified `CompanyId` / `TenantId`.
2. The verified `TenantContextDescriptor` is placed into `TenantContextHolder` (a thread-local storage).
3. `MDC.put("tenantId", tenantId)` binds the tenant ID to structured logs for tracing.
4. **Strict Tenant Paths:** For sensitive paths (`/api/recruitment/`, `/api/recruiter/`, `/api/company/`, etc.), if tenant resolution fails or does not match the requested resource, `TenantContextFilter` terminates the request with HTTP 403.
5. **Leak-Proof ThreadLocal Cleanup:**
   ```java
   try {
       filterChain.doFilter(request, response);
   } finally {
       TenantContextHolder.clear();
       MDC.remove("tenantId");
   }
   ```
   This guarantees that reused threads in the servlet thread pool never inherit state from previous transactions.

---

## 4. Internal Identity Propagation
When `GatewayForwardingService` proxies a request to an internal microservice:
- It appends the **verified** `InternalTenantContext.getTenantId()`.
- Downstream services independently validate that the caller is an authenticated internal service (`ROLE_INTERNAL_SERVICE`) before trusting the forwarded tenant header.

