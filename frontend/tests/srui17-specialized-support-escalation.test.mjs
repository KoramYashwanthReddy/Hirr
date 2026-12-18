// SRUI-17: Specialized Support Escalation React Governance
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { PROJECT_ROOT, assertSupportRoleWorkspace, readSupportRoleCorpus } from './helpers/support-react-contract.mjs';

test('SRUI-17: Specialized Support & Escalation React Workspaces Exist', () => {
  assertSupportRoleWorkspace('support-agent');
  assertSupportRoleWorkspace('support-specialist');
  assertSupportRoleWorkspace('escalation-manager');
});

test('SRUI-17: Escalation Manager Supports Action Drawers & Creation Modals', () => {
  const escCorpus = readSupportRoleCorpus('escalation-manager');
  assert.ok(escCorpus.includes('EscalationActionDrawer'), 'Must include EscalationActionDrawer');
  assert.ok(escCorpus.includes('EscalationCreateModal'), 'Must include EscalationCreateModal');
  assert.ok(escCorpus.includes('/api/v1/support/'), 'Escalation API must bind to /api/v1/support/ endpoints');
});

test('SRUI-17: Backend Escalation Service & Migration Exist', () => {
  const sql = path.join(PROJECT_ROOT, 'src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
  assert.ok(fs.existsSync(sql), 'Consolidated migration V1_57 must exist');
});
