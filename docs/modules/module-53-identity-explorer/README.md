# HIAM Module 53 — Identity Access Explorer, Effective Permissions & Access Governance

## Overview

Module 53 (`com.hyrrapp.common.iam.explorer`) provides centralized identity access discovery, effective permission analysis and simulation, and governed access assignment workflows across `SUPER_ADMIN`, `SYSTEM_ADMIN`, `SECURITY_ADMIN`, and read-only `AUDIT_ADMIN` / `COMPLIANCE_ADMIN` roles without duplicating identity or permission stores.

## Persistence (`V1_36__iam_identity_explorer_effective_access_module_53.sql`)

- `iam_m53_assignment_requests`: Tracks governed `ROLE_ASSIGNMENT`, `PERMISSION_GRANT`, `BULK_ASSIGNMENT`, `RENEWAL`, and `REVOCATION` requests with explicit `requested_state`, `approved_state`, `provisioning_state`, and `effective_state` separation, optimistic locking (`version`), and database-enforced `chk_iam_m53_no_self_approve` and `chk_iam_m53_no_self_execute`.
- `iam_m53_audit_history`: Append-only audit trail protected by `trg_iam_m53_audit_immutable` (`42501`).

## API Endpoints (`[api-route-redacted]`)

- `GET /identities`, `GET /identities/{principalId}`, `GET /identities/compare`
- `GET /identities/{principalId}/effective-access`, `POST /effective-access/simulate`, `GET /identities/{principalId}/effective-access/export`
- `POST /assignments/impact-preview`, `GET /assignments/requests`, `POST /assignments/requests`, `POST /assignments/requests/bulk`, `POST /assignments/requests/{requestId}/decision`, `POST /assignments/requests/{requestId}/execute` (fail-closed `PROVISIONING_BLOCKED` under `NO-GO`).

## Frontend Routes

- `/system-admin/security/identity-explorer`, `/super-admin/identity-explorer`, `/security-admin/identity-explorer`, `/audit-admin/identity-explorer` (read-only), `/compliance-admin/identity-explorer` (read-only), `/app/system-admin/security/identity-explorer`
- `/system-admin/security/effective-permissions`, `/super-admin/effective-permissions`, `/security-admin/effective-permissions`, `/audit-admin/effective-permissions` (read-only), `/compliance-admin/effective-permissions` (read-only), `/app/system-admin/security/effective-permissions`
- `/system-admin/security/access-governance`, `/super-admin/access-governance`, `/security-admin/access-governance`, `/audit-admin/access-governance` (read-only), `/compliance-admin/access-governance` (read-only), `/app/system-admin/security/access-governance`

## Integrated Readiness Gate

- **Implementation Readiness:** `READY`
- **Production Activation Readiness:** `NO-GO` until `IAM-R1`..`IAM-R6` are resolved and `V1_36` PostgreSQL integration tests execute in CI. Delegation (`Policy V1.0.0`) and `REDIS_ENABLED=false` remain disabled.
