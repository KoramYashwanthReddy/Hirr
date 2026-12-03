import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 50 remediation governance routes, sidebar, and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/remediation-governance/);
  assert.match(routes, /\/security-admin\/remediation-governance/);
  assert.match(routes, /\/audit-admin\/remediation-governance/);
  assert.match(routes, /\/compliance-admin\/remediation-governance/);

  const sidebar = read('features/roles/system-roles/data/admin-sidebar.data.ts');
  assert.match(sidebar, /rp-remediation-governance/);
  assert.match(sidebar, /M50/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminRemediationPage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 50 UI separates risk acceptance/exceptions from authorization grants', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/RemediationDashboardCards.tsx');
  assert.match(cards, /Risk acceptance and governance\s+exceptions never grant permissions/);
});

test('Module 50 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/remediation-governance.types.ts',
    'features/roles/system-roles/system-admin/api/remediation-governance.api.ts',
    'features/roles/system-roles/system-admin/hooks/useRemediationGovernance.ts',
    'features/roles/system-roles/system-admin/components/security/iam/RemediationDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/RemediationAndExceptionForms.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/RemediationCasesAndExceptionsTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/RemediationHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/RemediationGovernanceSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminRemediationPage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    const max = rel.endsWith('.ts') ? 150 : 250;
    assert.ok(lines <= max, `${rel} exceeds ${max} lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
