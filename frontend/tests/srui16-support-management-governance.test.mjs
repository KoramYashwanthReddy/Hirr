// SRUI-16: Support Management, Queues, Workload & Team Governance
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  assertSupportRoleWorkspace,
  readAdminSupportTicketsCorpus,
  readCompanySupportReactCorpus,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('Suite 1: Support Team Management API Client Integration', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(staffCorpus.includes('tab-support-teams') || staffCorpus.includes('data-tab="support-teams"'), 'Must include support-teams tab');
});

test('Suite 2: Support Teams & Governance React Workspaces', () => {
  assertSupportRoleWorkspace('support-team-lead');
  assertSupportRoleWorkspace('support-manager');
  assertSupportRoleWorkspace('support-admin');
});

test('Suite 3: Workload & Availability Supervision (Module 35)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  const leadCorpus = readSupportRoleCorpus('support-team-lead');
  assert.ok(staffCorpus.includes('agent-status-select'), 'Staff workspace must include availability selector');
  assert.ok(leadCorpus.includes('/api/v1/support/'), 'React support-team-lead must connect to support APIs');
});

test('Suite 4: Queues & Ticket Reassignment Oversight (Modules 32 & 33)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  const leadCorpus = readSupportRoleCorpus('support-team-lead');
  assert.ok(staffCorpus.includes('queues-routing'), 'Must include queues-routing tab');
  assert.ok(leadCorpus.includes('TeamLeadReassignModal') || leadCorpus.includes('reassign'), 'Team Lead React UI must support reassignment');
});

test('Suite 5: Scope Boundaries & Customer Separation', () => {
  const companyCorpus = readCompanySupportReactCorpus();
  assert.ok(!companyCorpus.includes('reassign'), 'Customer portal must not expose staff ticket reassignment');
});
