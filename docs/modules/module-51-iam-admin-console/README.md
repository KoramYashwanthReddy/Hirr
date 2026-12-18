# HIAM Module 51 — Enterprise IAM Administration Console & Governed Role Workspace

## Overview

Module 51 (`com.hyrrapp.common.iam.admin`) provides a centralized IAM administration command center and governed system role management workspace across `SUPER_ADMIN`, `SYSTEM_ADMIN`, `SECURITY_ADMIN`, and read-only `AUDIT_ADMIN` / `COMPLIANCE_ADMIN` roles without duplicating authoritative role or permission records.

## Persistence (`V1_34__iam_admin_dashboard_and_role_governance_module_51.sql`)

- `iam_admin_role_change_requests`: Tracks governed `CREATE_ROLE`, `CLONE_ROLE`, `UPDATE_METADATA`, and `TRANSITION_LIFECYCLE` requests with explicit `requested_state`, `approved_state`, `published_state`, and `effective_state` separation, optimistic locking (`version`), and database-enforced `chk_iam_m51_no_self_approve` and `chk_iam_m51_no_self_execute`.
- `iam_admin_activity_history`: Append-only administrative audit ledger protected by `trg_iam_m51_activity_immutable` (`42501`).

## API Endpoints (`[api-route-redacted]`)

- `GET /capabilities`, `GET /dashboard`, `GET /activity`
- `GET /roles`, `GET /roles/{roleId}`, `GET /roles/{roleId}/impact`, `GET /roles/{roleId}/versions/compare`, `GET /roles/{roleId}/identities`
- `GET /role-requests`, `POST /role-requests`, `POST /roles/{roleId}/clone-requests`, `POST /roles/{roleId}/metadata-requests`, `POST /roles/{roleId}/lifecycle-requests`
- `POST /role-requests/{requestId}/decision`, `POST /role-requests/{requestId}/publish` (delegates to `RoleRegistryGovernanceService` / `RoleRegistryCommandService` and fails closed under `NO-GO` / `RoleRegistryMutationAuthority`).

## Frontend Routes

- `/system-admin/security/iam-command-center`, `/super-admin/iam-command-center`, `/security-admin/iam-command-center`, `/audit-admin/iam-command-center` (read-only), `/compliance-admin/iam-command-center` (read-only), `/app/system-admin/security/iam-command-center`
- `/system-admin/security/role-management`, `/super-admin/role-management`, `/security-admin/role-management`, `/audit-admin/role-management` (read-only), `/compliance-admin/role-management` (read-only), `/app/system-admin/security/role-management`

## Integrated Readiness Gate

- **Implementation Readiness:** `READY`
- **Production Activation Readiness:** `NO-GO` until `IAM-R1`..`IAM-R6` are resolved and `V1_34` PostgreSQL integration tests execute in CI. Delegation (`Policy V1.0.0`) and `REDIS_ENABLED=false` remain disabled.
