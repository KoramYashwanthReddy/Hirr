// SRUI-24: Technical, Billing, Trust & Safety, Customer Success & Quality Auditor React UI
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportRoleWorkspace, readSupportRoleCorpus } from './helpers/support-react-contract.mjs';

test('SRUI-24: Specialist, Customer Success & Auditor React Dashboards Exist with API Clients', () => {
  const techDir = assertSupportRoleWorkspace('technical-support-specialist');
  assert.ok(fs.existsSync(path.join(techDir, 'api', 'technical-support.api.ts')), 'technical-support.api.ts must exist');
  assert.ok(fs.existsSync(path.join(techDir, 'components', 'TechnicalInspectDrawer.tsx')), 'TechnicalInspectDrawer.tsx must exist');

  const billDir = assertSupportRoleWorkspace('billing-support-specialist');
  assert.ok(fs.existsSync(path.join(billDir, 'api', 'billing-support.api.ts')), 'billing-support.api.ts must exist');
  assert.ok(fs.existsSync(path.join(billDir, 'components', 'BillingRefundModal.tsx')), 'BillingRefundModal.tsx must exist');

  const tsDir = assertSupportRoleWorkspace('trust-safety-specialist');
  assert.ok(fs.existsSync(path.join(tsDir, 'api', 'trust-safety.api.ts')), 'trust-safety.api.ts must exist');
  assert.ok(fs.existsSync(path.join(tsDir, 'components', 'TrustSafetyDetailDrawer.tsx')), 'TrustSafetyDetailDrawer.tsx must exist');

  const csDir = assertSupportRoleWorkspace('customer-success-manager');
  assert.ok(fs.existsSync(path.join(csDir, 'api', 'customer-success.api.ts')), 'customer-success.api.ts must exist');

  const qaDir = assertSupportRoleWorkspace('support-quality-auditor');
  assert.ok(fs.existsSync(path.join(qaDir, 'api', 'quality-auditor.api.ts')), 'quality-auditor.api.ts must exist');

  assertSupportRoleWorkspace('support-auditor');
  assertSupportRoleWorkspace('support-specialist');
});

test('SRUI-24: Specialist Roles Bind to Real Support APIs', () => {
  assert.ok(readSupportRoleCorpus('technical-support-specialist', false).includes('/api/v1/support/'));
  assert.ok(readSupportRoleCorpus('billing-support-specialist', false).includes('/api/v1/support/'));
  assert.ok(readSupportRoleCorpus('trust-safety-specialist', false).includes('/api/v1/support/'));
});
