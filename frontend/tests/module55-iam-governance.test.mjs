import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();

test('Module 55 routes are wired for SYSTEM_ADMIN, SUPER_ADMIN, SECURITY_ADMIN, AUDIT_ADMIN, and COMPLIANCE_ADMIN', () => {
  const routes = fs.readFileSync(path.join(root, 'frontend/src/app/routes.tsx'), 'utf8');
  for (const expected of [
    '/system-admin/security/policy-governance',
    '/super-admin/policy-governance',
    '/security-admin/policy-governance',
    '/audit-admin/policy-governance',
    '/compliance-admin/policy-governance',
    '/app/system-admin/security/policy-governance',
    '/system-admin/security/approval-inbox',
    '/super-admin/approval-inbox',
    '/security-admin/approval-inbox',
    '/audit-admin/approval-inbox',
    '/compliance-admin/approval-inbox',
    '/app/system-admin/security/approval-inbox',
  ]) {
    assert.ok(routes.includes(expected), `Missing route: ${expected}`);
  }
});

test('Module 55 API client and sections enforce fail-closed NO-GO and read-only governance mode', () => {
  const api = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/api/iam-governance.api.ts'),
    'utf8',
  );
  assert.ok(api.includes("const BASE = '/api/v1/iam/governance'"));
  assert.ok(api.includes('/policies/simulate'));
  assert.ok(api.includes('/policies/compare'));
  assert.ok(api.includes('/inbox/bulk-decision'));

  const policySection = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/sections/security/PolicyGovernanceSection.tsx'),
    'utf8',
  );
  assert.ok(policySection.includes('NO-GO'));
  assert.ok(policySection.includes('Isolated'));

  const inboxSection = fs.readFileSync(
    path.join(root, 'frontend/src/features/roles/system-roles/system-admin/sections/security/ApprovalInboxSection.tsx'),
    'utf8',
  );
  assert.ok(inboxSection.includes('Enterprise Governance'));
  assert.ok(inboxSection.includes('readOnly'));
});
