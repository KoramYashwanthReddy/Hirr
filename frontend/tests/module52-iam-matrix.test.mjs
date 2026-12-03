import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();

test('Module 52 routes are wired for SYSTEM_ADMIN, SUPER_ADMIN, SECURITY_ADMIN, AUDIT_ADMIN, and COMPLIANCE_ADMIN', () => {
  const routes = fs.readFileSync(path.join(root, 'frontend/src/app/routes.tsx'), 'utf8');
  for (const expected of [
    '/system-admin/security/permission-catalog',
    '/super-admin/permission-catalog',
    '/security-admin/permission-catalog',
    '/audit-admin/permission-catalog',
    '/compliance-admin/permission-catalog',
    '/system-admin/security/role-hierarchy',
    '/super-admin/role-hierarchy',
    '/security-admin/role-hierarchy',
    '/audit-admin/role-hierarchy',
    '/compliance-admin/role-hierarchy',
    '/system-admin/security/role-permission-matrix',
    '/super-admin/role-permission-matrix',
    '/security-admin/role-permission-matrix',
    '/audit-admin/role-permission-matrix',
    '/compliance-admin/role-permission-matrix',
  ]) {
    assert.ok(routes.includes(expected), `Missing route: ${expected}`);
  }
});

test('Module 52 API client and matrix grid enforce configured-vs-effective honesty and read-only mode', () => {
  const api = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/api/iam-matrix.api.ts'),
    'utf8',
  );
  assert.ok(api.includes("const BASE = '/api/v1/iam/matrix'"));
  assert.ok(api.includes('/catalog/permissions'));
  assert.ok(api.includes('/hierarchy/graph'));
  assert.ok(api.includes('/requests/bulk'));

  const grid = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/components/security/iam/RolePermissionMatrixGrid.tsx'),
    'utf8',
  );
  assert.ok(grid.includes('EXPLICIT_DENY'));
  assert.ok(grid.includes('INHERITED_ALLOW'));
  assert.ok(grid.includes('PROTECTED_BLOCKED'));
  assert.ok(grid.includes('CONDITIONAL'));
});
