import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(process.cwd(), 'frontend/src');
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('Module 47 access certification routes and readOnly oversight are wired', () => {
  const routes = read('app/routes.tsx');
  assert.match(routes, /\/system-admin\/security\/access-certification/);
  assert.match(routes, /\/security-admin\/access-certification/);
  assert.match(routes, /\/audit-admin\/access-certification/);
  assert.match(routes, /\/compliance-admin\/access-certification/);

  const page = read('features/roles/system-roles/common/pages/security/SystemAdminCertificationPage.tsx');
  assert.match(page, /AUDIT_ADMIN/);
  assert.match(page, /COMPLIANCE_ADMIN/);
  assert.match(page, /readOnly/);
});

test('Module 47 UI separates decision from remediation, forbids auto-retain, and keeps delegation disabled', () => {
  const cards = read('features/roles/system-roles/system-admin/components/security/iam/CertificationDashboardCards.tsx');
  assert.match(cards, /Unreviewed access is never auto-retained/);
  assert.match(cards, /DISABLED \(Policy V1\.0\.0\)/);

  const panel = read('features/roles/system-roles/system-admin/components/security/iam/CertificationCampaignsAndItemsPanel.tsx');
  assert.match(panel, /Review Decision/);
  assert.match(panel, /Remediation State/);
});

test('Module 47 frontend files respect complexity and strict TypeScript limits', () => {
  const files = [
    'features/roles/system-roles/system-admin/types/certification.types.ts',
    'features/roles/system-roles/system-admin/api/certification.api.ts',
    'features/roles/system-roles/system-admin/hooks/useCertification.ts',
    'features/roles/system-roles/system-admin/components/security/iam/CertificationDashboardCards.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/CertificationCampaignCreateForm.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/CertificationCampaignsAndItemsPanel.tsx',
    'features/roles/system-roles/system-admin/components/security/iam/CertificationHistoryDrawer.tsx',
    'features/roles/system-roles/system-admin/sections/security/CertificationSection.tsx',
    'features/roles/system-roles/common/pages/security/SystemAdminCertificationPage.tsx',
  ];
  for (const rel of files) {
    const content = read(rel);
    const lines = content.split('\n').length;
    assert.ok(lines <= 250, `${rel} exceeds 250 lines (${lines})`);
    assert.doesNotMatch(content, /:\s*any\b/, `${rel} contains forbidden any type`);
  }
});
