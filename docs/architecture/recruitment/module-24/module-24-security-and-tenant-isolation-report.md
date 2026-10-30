# Module 24 — Security & Tenant Isolation Report

## 1. Authentication & Principal Derivation

All hiring decision APIs enforce Spring Security authentication.
- Decision submitter identity is derived from `userRepository.findByEmail(userPrincipal.getUsername())`.
- Approver identity is derived strictly from the authenticated principal; client-supplied approver IDs or spoofed IDs in payloads are rejected or ignored.

---

## 2. Role-Based Access Control (RBAC)

1. **Candidate Blockade**:
   - Candidates (`ROLE_USER`) are strictly blocked from all decision endpoints (`UnauthorizedException: Access denied: candidate accounts cannot view or perform hiring decisions`).
   - Decision rationales, internal deliberations, and score summaries are never exposed on candidate endpoints.
2. **Submitter Roles**:
   - `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`.
3. **Approver Roles**:
   - Strictly restricted to `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`.
   - Method security: `@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`.

---

## 3. Tenant Boundary & Separation of Duties

1. **Multi-Tenant Scoping**:
   - Queries and mutations mandate `companyId`.
   - The engine validates that `application.companyId == companyId` and `decision.companyId == companyId`.
   - Cross-tenant requests throw `UnauthorizedException`.
2. **Anti-Self-Approval (Separation of Duties)**:
   - When a decision requires approval (`requiresApproval = TRUE`), the submitter (`decisionMakerId`) cannot approve their own submission (`BadRequestException: Separation of duties violation: Decision author cannot approve their own hiring decision`).

