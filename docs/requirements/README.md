# Requirements and traceability

This catalog describes capabilities and constraints evidenced by source structure. It does not assert that every user journey is complete or correct.

## Stable identifiers

- `REQ-0001`: Authenticated REST requests are subject to Spring Security filter-chain policy (`SecurityConfig.java`).
- `REQ-0002`: Persisted application data uses the configured PostgreSQL/JPA path (`application.yaml`, root POM).
- `REQ-0003`: Backend exposes application capabilities through controller mappings under `com.hyrrapp.modules`.
- `REQ-0004`: Frontend provides public landing routes and authentication flows (`frontend/src/app/routes.tsx`, `frontend/auth/`).
- `REQ-0005`: Runtime configuration is externally overridable through environment-backed Spring properties (`application.yaml`).

## Roles

The canonical global enum is `com.hyrrapp.modules.auth.entity.Role`: `USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_LEAD`, `SUPPORT_TEAM_LEAD`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`, `SUPPORT_QUALITY_AUDITOR`, `TECHNICAL_SUPPORT_SPECIALIST`, `BILLING_SUPPORT_SPECIALIST`, `TRUST_SAFETY_SPECIALIST`, `ESCALATION_MANAGER`, `CUSTOMER_SUCCESS_MANAGER`.

`CompanyRole` defines five company-scoped roles. `SupportRole` separately defines support roles. These are distinct role models and require identity/authority mapping to establish effective permissions. See [role audit](../audits/security.md).

## Traceability boundary

See the [Requirements Traceability Matrix](traceability-matrix.md) for `REQ-0001`–`REQ-0010` source and verification mapping. Exhaustive requirement → role → endpoint → test traceability across all 699 controllers is `UNVERIFIED`; creating unsupported role combinations would misstate authorization. Each module page records discovered role annotations where present.
