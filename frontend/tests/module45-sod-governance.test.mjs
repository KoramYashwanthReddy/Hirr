import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 45 SoD governance routes and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/sod-governance/);
  assert.match(routes, /\/security-admin\/sod-governance/);
  assert.match(routes, /\/audit-admin\/sod-governance/);
  assert.match(routes, /\/compliance-admin\/sod-governance/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminSodGovernancePage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 45 UI separates approval progress from execution status and keeps delegation disabled', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/SodDashboardCards.tsx');
  assert.match(cards, /Approval alone never executes an action/);
  assert.match(cards, /DISABLED \(Policy V1\.0\.0\)/);
  assert.match(cards, /Integrated Readiness Gate/);

  const table = read('features/roles/system-roles/system-admin/components/security/iam/SodActionRequestsPanel.tsx');
  assert.match(table, /Approval Progress/);
  assert.match(table, /Execution Status/);
  assert.match(table, /APPROVED_READY \(Not Executed\)/);
});

test('Module 45 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/sod-governance.types.ts',
    'features/roles/system-roles/system-admin/api/sod-governance.api.ts',
    'features/roles/system-roles/system-admin/hooks/useSodGovernance.ts',
    'features/roles/system-roles/system-admin/components/security/iam/SodDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/SodConflictMatrixPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/SodActionRequestsPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/SodHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/SodGovernanceSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminSodGovernancePage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
