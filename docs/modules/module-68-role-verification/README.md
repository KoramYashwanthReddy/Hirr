# HIAM Module 68 — Role verification implementation status

## Scope implemented in this checkout

Static inspection on 2026-12-05 found 33 `Role` enum values and 5 `CompanyRole` enum values. These are separate namespaces; matching names are not treated as equivalent. Company custom roles, persisted canonical roles, and legacy mappings are runtime database records, so no static total is asserted for them.

The IAM command center's **Role inventory** tab now displays definitions from both enums and live counts from `users`, `company_members`, `iam_canonical_roles`, and `iam_m54_company_custom_roles`. Operators can filter the displayed records and export the visible rows as CSV. The endpoint also returns mapping states and explicit migration blockers. Its counts represent source records, not verified permission, page, API, or workflow coverage.

The existing canonical role version snapshots now have a tenant-authorized paginated read at `GET /api/v1/support/role-registry/definitions/{roleId}/versions`. The service checks the role's tenant before querying snapshots. This closes a read path that previously rejected every request despite snapshots being persisted by governed role changes.

## Evidence and limits

- Enum sources: `src/main/java/com/hyrrapp/modules/auth/entity/Role.java`, `src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java`.
- Inventory source and API: `src/main/java/com/hyrrapp/common/iam/migration/IamMigrationPreflightService.java`, `IamMigrationPreflightController.java`.
- UI: `frontend/src/features/roles/system-roles/system-admin/sections/security/IamAdminDashboardSection.tsx` and `components/security/iam/IamMigrationPreflightPanel.tsx`.
- Snapshot persistence and history: `src/main/java/com/hyrrapp/common/contract/role/RoleRegistryCommandService.java`, `RoleRegistryService.java`, `RoleRegistryController.java`.
- The inventory endpoint requires a platform administration role. The version endpoint retains its existing support contract evaluator and also checks the principal and tenant in the service.

## Checks run on 2026-12-05

- `npm.cmd --prefix frontend run build`: passed (`tsc -b`, Vite, asset sync); Vite reported a large bundle warning.
- `node --test frontend/tests/roles-permissions-governance.test.mjs`: 3 passed, 0 failed.
- `npm.cmd --prefix frontend test`: started and reported at least two failures in older architecture assertions, then stopped after no further output for several minutes. No full-suite pass count is claimed.
- `.\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\.m2\repository' -o test -Dtest=RoleRegistryVersionHistoryTest`: failed during main-source compilation at the cached `netty-codec-dns-4.2.17.Final.jar`; targeted tests did not execute. The artifact was readable as a ZIP in a separate check, so the compiler failure remains unresolved.

This is a partial Module 68 implementation. No role-to-feature, page, API, or permission coverage claim is made. Persistent verification executions, discrepancies, corrective actions, comprehensive role/workspace/API coverage, company switching workflows, and PostgreSQL/Redis/end-to-end verification remain open. The existing IAM activation decision remains `NO_GO`; this work does not activate assignments or expand permissions.
