import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 48 access risk routes, sidebar, and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/access-risk/);
  assert.match(routes, /\/security-admin\/access-risk/);
  assert.match(routes, /\/audit-admin\/access-risk/);
  assert.match(routes, /\/compliance-admin\/access-risk/);

  const sidebar = read('features/roles/system-roles/data/admin-sidebar.data.ts');
  assert.match(sidebar, /rp-access-risk/);
  assert.match(sidebar, /M48/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminAccessRiskPage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 48 UI surfaces telemetry gap and fail-closed auto-remediation posture', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/AccessRiskDashboardCards.tsx');
  assert.match(cards, /Auto-remediation disabled/);
  assert.match(cards, /Insufficient Telemetry/);
});

test('Module 48 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/access-risk.types.ts',
    'features/roles/system-roles/system-admin/api/access-risk.api.ts',
    'features/roles/system-roles/system-admin/hooks/useAccessRisk.ts',
    'features/roles/system-roles/system-admin/components/security/iam/AccessRiskDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/AccessRiskPolicyAndScanPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/AccessRiskFindingsTable.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/AccessRiskHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/AccessRiskSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminAccessRiskPage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
