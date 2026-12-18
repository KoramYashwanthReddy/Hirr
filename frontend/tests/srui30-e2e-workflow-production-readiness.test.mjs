// SRUI-30: End-to-End Support Workflows & Production Readiness
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  SUPPORT_ROLE_MAP,
  assertSupportRoleWorkspace,
  assertSupportRoutesRegistered,
  assertSupportSharedShellAndSecurity,
  readCompanySupportReactCorpus,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('SRUI-30: Complete Cross-Role Support React Ecosystem & Auth Routing', () => {
  assertSupportSharedShellAndSecurity();
  assertSupportRoutesRegistered(Object.keys(SUPPORT_ROLE_MAP));
  for (const key of Object.keys(SUPPORT_ROLE_MAP)) {
    assertSupportRoleWorkspace(key);
  }
});

test('SRUI-30: Customer-to-Staff End-to-End Support API Separation', () => {
  const customerCorpus = readCompanySupportReactCorpus();
  const agentCorpus = readSupportRoleCorpus('support-agent');
  assert.ok(customerCorpus.includes('/api/v1/support/ticket-requests/guided-submit'), 'Customer flow must submit guided tickets');
  assert.ok(agentCorpus.includes('/api/v1/support/'), 'Agent flow must handle staff support APIs');
  assert.ok(!customerCorpus.includes('/internal-notes'), 'Customer flow must preserve internal note confidentiality');
});
