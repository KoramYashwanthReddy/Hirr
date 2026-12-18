// SRUI-29: Notifications, Alerts & Realtime Support Workflows
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { PROJECT_ROOT, SUPPORT_ROLES_ROOT, readSupportRoleCorpus } from './helpers/support-react-contract.mjs';

test('SRUI-29: Live Chat & Realtime State Views Implemented in React Support Agent', () => {
  const agentCorpus = readSupportRoleCorpus('support-agent', false);
  assert.ok(agentCorpus.includes('AgentLiveChatSection'), 'Must include AgentLiveChatSection');
  assert.ok(fs.existsSync(path.join(SUPPORT_ROLES_ROOT, 'support-agent', 'api', 'support-agent-chat.api.ts')), 'support-agent-chat.api.ts must exist');
  assert.ok(fs.existsSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportStateView.tsx')), 'SupportStateView.tsx must exist for loading/error/empty alerts');
});

test('SRUI-29: Backend Support Notification Domain Exists', () => {
  assert.ok(fs.existsSync(path.join(PROJECT_ROOT, 'src/main/java/com/hyrrapp/modules/support')), 'modules/support must exist');
});
