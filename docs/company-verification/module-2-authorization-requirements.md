# Module 2 — Security & Authorization Requirements

## 1. Security Architecture Principles
All verification operations follow strict zero-trust authorization:
- **No Client-Supplied Permissions**: Client claims, roles, or company IDs from query params or headers are never trusted. All access decisions use `SecurityContextHolder.getContext().getAuthentication()` and server-side database lookups.
- **Tenant Isolation**: Users cannot read, start, save, or submit verification stages for any company other than the ones where they hold active membership.
- **Role-Based Access Control (RBAC)**: Distinct permissions for Company Owner, Reviewer, and Super Admin.

## 2. Role & Permission Matrix

| Operation | Target Endpoint | Required Role / Permission | Verification Mechanism |
| :--- | :--- | :--- | :--- |
| View Company Workflow | `GET /api/company-verification/workflow` | Authenticated (`ROLE_USER`, `ROLE_COMPANY_OWNER`) | `CompanyMemberRepository.findByCompanyIdAndUserId` must exist. |
| Start / Save / Submit Stage | `POST /api/company-verification/workflow/stages/**` | Authenticated Company Member | Verified membership. Cross-tenant access throws HTTP 403 `AccessDeniedException`. |
| Review / Adjudicate Stage | `POST /api/company-verification/workflow/stages/{key}/review` | `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` | `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` + Anti-Self-Approval check. |
| Reopen Completed Stage | `POST /api/company-verification/workflow/stages/{key}/reopen` | `ROLE_SUPER_ADMIN` | `@PreAuthorize("hasRole('SUPER_ADMIN')")`. |
| Configure Workflows (CRUD, Validate) | `/api/admin/verification-workflows/**` | `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` | `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`. |
| Publish Workflow Version | `POST /api/admin/verification-workflows/versions/{id}/publish` | `ROLE_SUPER_ADMIN` | Audited action requiring valid DAG. |

## 3. Anti-Self-Approval (Conflict of Interest Protection)
Under compliance rules, an employee or contractor of a company must not be allowed to act as the compliance reviewer approving their own company's verification.
Implemented in [VerificationStateMachineServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationStateMachineServiceImpl.java#L230-L245):
```java
boolean isAffiliated = companyMemberRepository.findByCompanyIdAndUserId(companyId, reviewerUser.getId()).isPresent();
if (isAffiliated) {
    log.warn("Anti-Self-Approval violation attempt by reviewer {} for company {}", reviewerEmail, companyId);
    throw new AccessDeniedException("Reviewer cannot adjudicate verification for a company they belong to (Anti-Self-Approval violation).");
}
```

## 4. Input Sanitization & Confidentiality
- All stage input text is sanitized against XSS.
- Sensitive credentials, document tokens, and audit reasons are scrubbed from general log output using bounded masks.
