import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 43 temporal access routes and role-scoped readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/temporal-access/);
  assert.match(routes, /\/security-admin\/temporal-access/);
  assert.match(routes, /\/audit-admin\/temporal-access/);
  assert.match(routes, /\/compliance-admin\/temporal-access/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminTemporalAccessPage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 43 UI enforces backend-authoritative UTC notice, tier limits, and delegation disabled', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/TemporalAccessDashboardCards.tsx');
  assert.match(cards, /effectiveFrom <= now < expiresAt|effectiveFrom &lt;= now &lt; expiresAt/);
  assert.match(cards, /DISABLED \(Policy V1\.0\.0\)/);

  const form = read('features/roles/system-roles/system-admin/components/security/iam/TemporalAccessCreateForm.tsx');
  assert.match(form, /Max 7 days/);
  assert.match(form, /Max 24 hours/);
  assert.match(form, /Max 4 hours/);
  assert.match(form, /Max 60 minutes/);
});

test('Module 43 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/temporal-access.types.ts',
    'features/roles/system-roles/system-admin/api/temporal-access.api.ts',
    'features/roles/system-roles/system-admin/hooks/useTemporalAccess.ts',
    'features/roles/system-roles/system-admin/components/security/iam/TemporalAccessDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/TemporalAccessCreateForm.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/TemporalAccessTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/TemporalAccessHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/TemporalAccessSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminTemporalAccessPage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
