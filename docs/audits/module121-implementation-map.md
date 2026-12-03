# Module 121 Implementation Map

- Module 121: Enterprise Tenant Isolation and Cross-Company Security
- Phase: 25
- Architecture: modular monolith
- Tenant context: `TenantContextFilter`, `TenantAuthorizationService`, and active `CompanyMember` membership checks.
- Resource boundary: company-scoped repositories and ownership checks for support tickets, attachments, and ticket messages.
- Anti-IDOR behavior: unauthorized resources resolve as not found or are rejected before mutation.
- Mutation governance: support auditors are read-only; privileged changes are audit logged.
- Verification: `frontend/tests/module121-tenant-isolation.test.mjs`; backend runtime and database integration verification remain required.
