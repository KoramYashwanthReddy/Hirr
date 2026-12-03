import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 46 JML lifecycle routes and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/jml-lifecycle/);
  assert.match(routes, /\/security-admin\/jml-lifecycle/);
  assert.match(routes, /\/audit-admin\/jml-lifecycle/);
  assert.match(routes, /\/compliance-admin\/jml-lifecycle/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminJmlLifecyclePage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 46 UI separates lifecycle states and keeps delegation disabled', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/JmlDashboardCards.tsx');
  assert.match(cards, /Requested, Approved, Provisioned, Revoked &amp; Verified states are tracked separately/);
  assert.match(cards, /DISABLED \(Policy V1\.0\.0\)/);
});

test('Module 46 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/jml-lifecycle.types.ts',
    'features/roles/system-roles/system-admin/api/jml-lifecycle.api.ts',
    'features/roles/system-roles/system-admin/hooks/useJmlLifecycle.ts',
    'features/roles/system-roles/system-admin/components/security/iam/JmlDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/JmlCaseCreateForm.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/JmlCasesTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/JmlHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/JmlLifecycleSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminJmlLifecyclePage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
