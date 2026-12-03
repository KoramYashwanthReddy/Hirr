import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 44 privileged access routes and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/privileged-access/);
  assert.match(routes, /\/security-admin\/privileged-access/);
  assert.match(routes, /\/audit-admin\/privileged-access/);
  assert.match(routes, /\/compliance-admin\/privileged-access/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminPrivilegedAccessPage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 44 UI enforces no standing privileges, delegation disabled, and fail-closed blocked state', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/PamDashboardCards.tsx');
  assert.match(cards, /Eligibility grants zero active permissions/);
  assert.match(cards, /DISABLED \(Policy V1\.0\.0\)/);

  const table = read('features/roles/system-roles/system-admin/components/security/iam/PamSessionsTable.tsx');
  assert.match(table, /ACTIVATION_BLOCKED/);
  assert.match(table, /Fail-closed: authority unverified/);
});

test('Module 44 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/privileged-access.types.ts',
    'features/roles/system-roles/system-admin/api/privileged-access.api.ts',
    'features/roles/system-roles/system-admin/hooks/usePrivilegedAccess.ts',
    'features/roles/system-roles/system-admin/components/security/iam/PamDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/PamEligibilityPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/PamSessionCreateForm.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/PamSessionsTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/PamHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/PrivilegedAccessSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminPrivilegedAccessPage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
