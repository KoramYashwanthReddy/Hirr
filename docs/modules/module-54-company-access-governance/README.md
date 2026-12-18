# HIAM Module 54 — Company Access Governance, Custom Roles & Organization Governance

## Overview

Module 54 (`com.hyrrapp.common.iam.company`) provides tenant-isolated company access administration, company custom role governance, and organizational hierarchy governance for `COMPANY_OWNER`, `COMPANY_ADMIN`, and authorized platform governance roles (`SUPER_ADMIN`, `SYSTEM_ADMIN`, `SECURITY_ADMIN`, read-only `AUDIT_ADMIN` / `COMPLIANCE_ADMIN`).

## Persistence (`V1_37__iam_company_access_governance_module_54.sql`)

- `iam_m54_org_units` & `iam_m54_org_unit_members`: Tenant-scoped organizational hierarchy (`DEPARTMENT`, `TEAM`, `BRANCH`, `WORKSPACE`) with `chk_iam_m54_no_self_parent` and explicit membership isolation.
- `iam_m54_company_custom_roles`: Company custom role definitions (`DRAFT` -> `APPROVED` -> `PUBLISHED` -> `RETIRED`) bounded by company permission ceilings.
- `iam_m54_company_governance_requests`: Tracks governed custom role, membership lifecycle, ownership transfer, and org restructure requests with `chk_iam_m54_no_self_approve` and `chk_iam_m54_no_self_execute`.
- `iam_m54_audit_history`: Append-only company governance audit ledger protected by `trg_iam_m54_audit_immutable` (`42501`).

## API Endpoints (`[api-route-redacted]`)

- `GET /authorized-companies`, `GET /{tenantId}/dashboard`, `GET /{tenantId}/members`, `POST /{tenantId}/members/lifecycle-requests`, `POST /{tenantId}/ownership-transfer-requests`
- `GET /{tenantId}/custom-roles`, `POST /{tenantId}/custom-roles/requests`
- `GET /{tenantId}/org-units`, `POST /{tenantId}/org-units`, `POST /{tenantId}/org-units/{unitId}/reparent`, `GET /{tenantId}/org-units/{unitId}/members`, `POST /{tenantId}/org-units/{unitId}/members`, `POST /{tenantId}/org-units/transfer`, `GET /{tenantId}/org-units/compare`
- `GET /{tenantId}/requests`, `POST /{tenantId}/requests/{requestId}/decision`, `POST /{tenantId}/requests/{requestId}/execute` (fail-closed under `NO-GO`).

## Frontend Routes

- `/company-owner/access-governance`, `/company-owner/custom-roles`, `/company-owner/org-governance`
- `/company-admin/access-governance`, `/company-admin/custom-roles`, `/company-admin/org-governance`
- `/system-admin/security/company-governance`, `/super-admin/company-governance`, `/security-admin/company-governance`, `/audit-admin/company-governance` (read-only), `/compliance-admin/company-governance` (read-only), `/app/system-admin/security/company-governance`

## Integrated Readiness Gate

- **Implementation Readiness:** `READY`
- **Production Activation Readiness:** `NO-GO` until `IAM-R1`..`IAM-R6` are resolved and `V1_37` PostgreSQL integration tests execute in CI. Delegation (`Policy V1.0.0`) and `REDIS_ENABLED=false` remain disabled.
