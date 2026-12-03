import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();

test('Module 54 routes are wired for COMPANY_OWNER, COMPANY_ADMIN, SYSTEM_ADMIN, SUPER_ADMIN, SECURITY_ADMIN, AUDIT_ADMIN, and COMPLIANCE_ADMIN', () => {
  const routes = fs.readFileSync(path.join(root, 'frontend/src/app/routes.tsx'), 'utf8');
  for (const expected of [
    '/company-owner/access-governance',
    '/company-owner/custom-roles',
    '/company-owner/org-governance',
    '/company-admin/access-governance',
    '/company-admin/custom-roles',
    '/company-admin/org-governance',
    '/system-admin/security/company-governance',
    '/super-admin/company-governance',
    '/security-admin/company-governance',
    '/audit-admin/company-governance',
    '/compliance-admin/company-governance',
  ]) {
    assert.ok(routes.includes(expected), `Missing route: ${expected}`);
  }
});

test('Module 54 API client and company governance UI enforce tenant scoping and permission ceilings', () => {
  const api = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/company-roles/common/api/iam-company.api.ts'),
    'utf8',
  );
  assert.ok(api.includes("const BASE = '/api/v1/iam/company'"));
  assert.ok(api.includes('/authorized-companies'));
  assert.ok(api.includes('/custom-roles'));
  assert.ok(api.includes('/org-units'));

  const section = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/company-roles/common/sections/CompanyAccessGovernanceSection.tsx'),
    'utf8',
  );
  assert.ok(section.includes('Permission Ceiling'));
  assert.ok(section.includes("activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN'"));
});
