// SRUI-23: Support Manager, Support Admin & Escalation Manager React UI Verification
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportRoleWorkspace, readSupportRoleCorpus } from './helpers/support-react-contract.mjs';

test('SRUI-23 Suite 1: Support Manager React Dashboard Verification', () => {
  const dir = assertSupportRoleWorkspace('support-manager');
  assert.ok(fs.existsSync(path.join(dir, 'components', 'ManagerRosterSection.tsx')), 'ManagerRosterSection.tsx must exist');
  assert.ok(fs.existsSync(path.join(dir, 'components', 'ManagerCapacityModal.tsx')), 'ManagerCapacityModal.tsx must exist');
  assert.ok(fs.existsSync(path.join(dir, 'api', 'support-manager.api.ts')), 'support-manager.api.ts must exist');
  assert.ok(readSupportRoleCorpus('support-manager', false).includes('SUPPORT_MANAGER'), 'Must reference SUPPORT_MANAGER');
});

test('SRUI-23 Suite 2: Support Admin React Dashboard Verification', () => {
  const dir = assertSupportRoleWorkspace('support-admin');
  assert.ok(fs.existsSync(path.join(dir, 'components', 'SupportAdminTablesSection.tsx')), 'SupportAdminTablesSection.tsx must exist');
  assert.ok(fs.existsSync(path.join(dir, 'components', 'SupportAdminCreateModal.tsx')), 'SupportAdminCreateModal.tsx must exist');
  assert.ok(fs.existsSync(path.join(dir, 'api', 'support-admin.api.ts')), 'support-admin.api.ts must exist');
  assert.ok(readSupportRoleCorpus('support-admin', false).includes('SUPPORT_ADMIN'), 'Must reference SUPPORT_ADMIN');
});

test('SRUI-23 Suite 3: Escalation Manager React Dashboard Verification', () => {
  const dir = assertSupportRoleWorkspace('escalation-manager');
  assert.ok(fs.existsSync(path.join(dir, 'components', 'EscalationActionDrawer.tsx')), 'EscalationActionDrawer.tsx must exist');
  assert.ok(fs.existsSync(path.join(dir, 'api', 'escalation-manager.api.ts')), 'escalation-manager.api.ts must exist');
  assert.ok(readSupportRoleCorpus('escalation-manager', false).includes('ESCALATION_MANAGER'), 'Must reference ESCALATION_MANAGER');
});
