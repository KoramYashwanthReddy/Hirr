// SRUI-22: Support Agent & Support Team Lead React UI Verification
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  SUPPORT_ROLES_ROOT,
  assertSupportRoleWorkspace,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('SRUI-22 Suite 1: Support Agent React Workspace Verification', () => {
  const agentDir = assertSupportRoleWorkspace('support-agent');
  assert.ok(fs.existsSync(path.join(agentDir, 'components', 'AgentTicketDrawer.tsx')), 'AgentTicketDrawer.tsx must exist');
  assert.ok(fs.existsSync(path.join(agentDir, 'components', 'AgentLiveChatSection.tsx')), 'AgentLiveChatSection.tsx must exist');
  assert.ok(fs.existsSync(path.join(agentDir, 'api', 'support-agent.api.ts')), 'support-agent.api.ts must exist');
  const corpus = readSupportRoleCorpus('support-agent', false);
  assert.ok(corpus.includes('/api/v1/support/'), 'Support Agent must call /api/v1/support/ endpoints');
  assert.ok(corpus.includes('SUPPORT_AGENT'), 'Support Agent must declare SUPPORT_AGENT role');
});

test('SRUI-22 Suite 2: Support Team Lead React Supervision Hub Verification', () => {
  const leadDir = assertSupportRoleWorkspace('support-team-lead');
  assert.ok(fs.existsSync(path.join(leadDir, 'components', 'TeamLeadRosterSection.tsx')), 'TeamLeadRosterSection.tsx must exist');
  assert.ok(fs.existsSync(path.join(leadDir, 'components', 'TeamLeadReassignModal.tsx')), 'TeamLeadReassignModal.tsx must exist');
  assert.ok(fs.existsSync(path.join(leadDir, 'api', 'support-team-lead.api.ts')), 'support-team-lead.api.ts must exist');
  const corpus = readSupportRoleCorpus('support-team-lead', false);
  assert.ok(corpus.includes('SUPPORT_TEAM_LEAD'), 'Support Team Lead must declare SUPPORT_TEAM_LEAD role');
  assert.ok(fs.existsSync(path.join(SUPPORT_ROLES_ROOT, 'support-lead', 'components', 'SupportLeadQueueSection.tsx')), 'SupportLeadQueueSection.tsx must exist');
});
