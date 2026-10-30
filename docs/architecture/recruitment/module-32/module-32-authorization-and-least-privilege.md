# Module 32: Authorization & Least Privilege

## 1. Principles of Least Privilege
Authentication establishes identity; authorization dictates permitted actions. HirrApp enforces defense-in-depth authorization across two distinct layers:
1. **Network & Filter Chain Layer (`SecurityConfig.java`):** Coarse-grained URL pattern matching and role enforcement.
2. **Business Service Layer (`@PreAuthorize` & Method Security):** Fine-grained tenant, company, and resource-ownership verification.

---

## 2. Server-Side Role Enforcement in `SecurityConfig.java`

```java
// Internal Service Boundary
.requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")

// Operational Gateway Routes
.requestMatchers("/api/v1/gateway/routes").hasAnyRole("ADMIN", "SUPER_ADMIN")

// Super-Admin & Platform Administration
.requestMatchers("/api/super-admin/**").hasRole("SUPER_ADMIN")
.requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
.requestMatchers("/actuator/**").hasAnyRole("ADMIN", "SUPER_ADMIN")

// Recruiter & Hiring Team Workflows (Modules 14–31)
.requestMatchers("/api/recruitment/**", "/api/v1/recruitment/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER")
.requestMatchers("/api/recruiter/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")
.requestMatchers("/api/hiring-manager/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "HIRING_MANAGER")
.requestMatchers("/api/interviewer/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "INTERVIEWER")

// Operations & Distributed Consistency (Modules 30 & 31)
.requestMatchers("/api/v1/recruiter/consistency/**", "/api/v1/admin/recruitment/consistency/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")
.requestMatchers("/api/v1/recruiter/consumer-inbox/**", "/api/v1/admin/recruitment/consumer-inbox/**")
    .hasAnyRole("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER")

// Candidate Portal Workflows
.requestMatchers("/api/candidate/**", "/api/v1/candidate/**").authenticated()

// Default Deny
.anyRequest().authenticated()
```

---

## 3. Defense Against Privilege Escalation
1. **No Client-Supplied Roles:** Roles are never read from request headers, JSON request bodies, or query parameters. Roles are extracted exclusively from the cryptographically verified JWT claims loaded into `UserPrincipal`.
2. **Resource Ownership Verification:** A user with `ROLE_RECRUITER` in Company A cannot access or modify job applications, interviews, or offers belonging to Company B. Resource ownership checks are enforced by `CompanySecurityEvaluator`, `TenantAuthorizationService`, and service implementations.
3. **No UI-Only Security:** Hiding UI elements (e.g. "Accept Offer" or "Confirm Hire" buttons) is treated purely as UX convenience; every corresponding API endpoint independently executes server-side validation.

