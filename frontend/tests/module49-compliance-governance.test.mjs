import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 49 compliance governance routes, sidebar, and AUDIT_ADMIN readOnly are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/compliance-governance/);
  assert.match(routes, /\/security-admin\/compliance-governance/);
  assert.match(routes, /\/audit-admin\/compliance-governance/);
  assert.match(routes, /\/compliance-admin\/compliance-governance/);

  const sidebar = read('features/roles/system-roles/data/admin-sidebar.data.ts');
  assert.match(sidebar, /rp-compliance-governance/);
  assert.match(sidebar, /M49/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminCompliancePage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 49 UI distinguishes configured, implemented, verified controls and forbids certification claims', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/ComplianceDashboardCards.tsx');
  assert.match(cards, /Configured Controls/);
  assert.match(cards, /Implemented Controls/);
  assert.match(cards, /Verified Controls/);
  assert.match(cards, /no automated regulatory certification is claimed/);
});

test('Module 49 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/compliance-governance.types.ts',
    'features/roles/system-roles/system-admin/api/compliance-governance.api.ts',
    'features/roles/system-roles/system-admin/hooks/useComplianceGovernance.ts',
    'features/roles/system-roles/system-admin/components/security/iam/ComplianceDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/CompliancePoliciesAndControlsPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/ComplianceControlsAndEvidenceTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/ComplianceHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/ComplianceGovernanceSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminCompliancePage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    const max = rel.endsWith('.ts') ? 150 : 250;
    assert.ok(lines <= max, `${rel} exceeds ${max} lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
