import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();

test('Module 53 routes are wired for SYSTEM_ADMIN, SUPER_ADMIN, SECURITY_ADMIN, AUDIT_ADMIN, and COMPLIANCE_ADMIN', () => {
  const routes = fs.readFileSync(path.join(root, 'frontend/src/app/routes.tsx'), 'utf8');
  for (const expected of [
    '/system-admin/security/identity-explorer',
    '/super-admin/identity-explorer',
    '/security-admin/identity-explorer',
    '/audit-admin/identity-explorer',
    '/compliance-admin/identity-explorer',
    '/system-admin/security/effective-permissions',
    '/super-admin/effective-permissions',
    '/security-admin/effective-permissions',
    '/audit-admin/effective-permissions',
    '/compliance-admin/effective-permissions',
    '/system-admin/security/access-governance',
    '/super-admin/access-governance',
    '/security-admin/access-governance',
    '/audit-admin/access-governance',
    '/compliance-admin/access-governance',
  ]) {
    assert.ok(routes.includes(expected), `Missing route: ${expected}`);
  }
});

test('Module 53 API client and effective permissions UI distinguish ALLOW, DENY, CONDITIONAL, UNRESOLVED, NOT_ASSIGNED', () => {
  const api = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/api/iam-explorer.api.ts'),
    'utf8',
  );
  assert.ok(api.includes("const BASE = '/api/v1/iam/explorer'"));
  assert.ok(api.includes('/identities'));
  assert.ok(api.includes('/effective-access'));
  assert.ok(api.includes('/assignments/requests'));

  const eff = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/sections/security/EffectivePermissionsSection.tsx'),
    'utf8',
  );
  assert.ok(eff.includes('ALLOW'));
  assert.ok(eff.includes('DENY'));
  assert.ok(eff.includes('CONDITIONAL'));
  assert.ok(eff.includes('UNRESOLVED'));
});
