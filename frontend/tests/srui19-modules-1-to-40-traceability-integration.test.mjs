// SRUI-19: Modules 1 to 40 End-to-End Traceability & React Integration
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  PROJECT_ROOT,
  assertSupportRoleWorkspace,
  readAdminSupportTicketsCorpus,
  readCompanySupportReactCorpus,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('SRUI-19: Customer, Admin & Support-Role Workspaces Are All Present', () => {
  assertSupportRoleWorkspace('support-agent');
  assertSupportRoleWorkspace('support-team-lead');
  assertSupportRoleWorkspace('support-manager');
  assertSupportRoleWorkspace('support-admin');
  const companyCorpus = readCompanySupportReactCorpus();
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(companyCorpus.includes('/api/v1/support/customer/'), 'Customer React portal must bind to customer endpoints');
  assert.ok(staffCorpus.includes('/api/v1/support/'), 'Admin support-tickets must bind to support endpoints');
});

test('SRUI-19: Support React Modules Expose Module Console & Directory', () => {
  const modCorpus = readSupportRoleCorpus('modules');
  assert.ok(modCorpus.includes('SupportModuleConsole'), 'Must expose SupportModuleConsole');
  assert.ok(modCorpus.includes('SupportModulesDirectorySection'), 'Must expose SupportModulesDirectorySection');
});

test('SRUI-19: Core Support Backend Package Exists', () => {
  assert.ok(fs.existsSync(path.join(PROJECT_ROOT, 'src/main/java/com/hyrrapp/modules/support')), 'modules/support must exist');
});
