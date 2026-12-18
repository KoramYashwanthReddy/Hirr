# HIAM Module 52 — Permission Catalog, Role Hierarchy Explorer & Role-Permission Matrix

## Overview

Module 52 (`com.hyrrapp.common.iam.matrix`) provides a centralized permission catalog, interactive role hierarchy explorer, and enterprise role-permission matrix across `SUPER_ADMIN`, `SYSTEM_ADMIN`, `SECURITY_ADMIN`, and read-only `AUDIT_ADMIN` / `COMPLIANCE_ADMIN` roles without duplicating canonical role or permission registries.

## Persistence (`V1_35__iam_permission_catalog_hierarchy_matrix_module_52.sql`)

- `iam_m52_permission_metadata`: Governance lifecycle, protected/non-delegable flags, conditional rules, dependencies, and conflicts keyed by `permission_key`.
- `iam_m52_permission_bundles` & `iam_m52_permission_bundle_items`: Governed permission bundles and templates.
- `iam_m52_role_permission_mappings`: Configured role-permission mappings (`ALLOW` / `EXPLICIT_DENY`) separated from effective enforcement (`NO-GO`).
- `iam_m52_mapping_change_requests`: Governed bulk mapping, permission metadata, and hierarchy change requests enforcing `chk_iam_m52_no_self_approve` and `chk_iam_m52_no_self_execute`.
- `iam_m52_audit_history`: Append-only audit trail protected by `trg_iam_m52_audit_immutable` (`42501`).

## API Endpoints (`[api-route-redacted]`)

- `GET /catalog/summary`, `GET /catalog/permissions`, `GET /catalog/permissions/{permissionKey}`, `GET /catalog/bundles`, `POST /catalog/metadata-requests`
- `GET /hierarchy/graph`, `GET /hierarchy/compare`, `POST /hierarchy/requests`
- `GET /grid`, `GET /compare-roles`, `POST /impact-preview`, `GET /requests`, `POST /requests/bulk`, `POST /requests/{requestId}/decision`, `POST /requests/{requestId}/publish` (fail-closed under `NO-GO`), `GET /export`

## Frontend Routes

- `/system-admin/security/permission-catalog`, `/super-admin/permission-catalog`, `/security-admin/permission-catalog`, `/audit-admin/permission-catalog` (read-only), `/compliance-admin/permission-catalog` (read-only), `/app/system-admin/security/permission-catalog`
- `/system-admin/security/role-hierarchy`, `/super-admin/role-hierarchy`, `/security-admin/role-hierarchy`, `/audit-admin/role-hierarchy` (read-only), `/compliance-admin/role-hierarchy` (read-only), `/app/system-admin/security/role-hierarchy`
- `/system-admin/security/role-permission-matrix`, `/super-admin/role-permission-matrix`, `/security-admin/role-permission-matrix`, `/audit-admin/role-permission-matrix` (read-only), `/compliance-admin/role-permission-matrix` (read-only), `/app/system-admin/security/role-permission-matrix`

## Integrated Readiness Gate

- **Implementation Readiness:** `READY`
- **Production Activation Readiness:** `NO-GO` until `IAM-R1`..`IAM-R6` are resolved and `V1_35` PostgreSQL integration tests execute in CI. Delegation (`Policy V1.0.0`) and `REDIS_ENABLED=false` remain disabled.
