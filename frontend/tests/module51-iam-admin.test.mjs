import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();

test('Module 51 routes are wired for SYSTEM_ADMIN, SUPER_ADMIN, SECURITY_ADMIN, AUDIT_ADMIN, and COMPLIANCE_ADMIN', () => {
  const routes = fs.readFileSync(path.join(root, 'frontend/src/app/routes.tsx'), 'utf8');
  for (const expected of [
    '/system-admin/security/iam-command-center',
    '/super-admin/iam-command-center',
    '/security-admin/iam-command-center',
    '/audit-admin/iam-command-center',
    '/compliance-admin/iam-command-center',
    '/system-admin/security/role-management',
    '/super-admin/role-management',
    '/security-admin/role-management',
    '/audit-admin/role-management',
    '/compliance-admin/role-management',
  ]) {
    assert.ok(routes.includes(expected), `Missing route: ${expected}`);
  }
});

test('Module 51 sidebar entries and API client use real /api/v1/iam/admin endpoints', () => {
  const sidebar = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/data/admin-sidebar.data.ts'),
    'utf8',
  );
  assert.ok(sidebar.includes('/system-admin/security/iam-command-center'));
  assert.ok(sidebar.includes('/system-admin/security/role-management'));

  const api = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/api/iam-admin.api.ts'),
    'utf8',
  );
  assert.ok(api.includes("const BASE = '/api/v1/iam/admin'"));
  assert.ok(api.includes('/capabilities'));
  assert.ok(api.includes('/dashboard'));
  assert.ok(api.includes('/roles'));
  assert.ok(api.includes('/role-requests'));
});

test('Module 51 UI preserves read-only mode and separates requested/approved/published/effective states', () => {
  const roleSection = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/sections/security/IamRoleManagementSection.tsx'),
    'utf8',
  );
  assert.ok(roleSection.includes('Requested'));
  assert.ok(roleSection.includes('Approved'));
  assert.ok(roleSection.includes('Published'));
  assert.ok(roleSection.includes('Effective'));
  assert.ok(roleSection.includes("activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN'"));
});
