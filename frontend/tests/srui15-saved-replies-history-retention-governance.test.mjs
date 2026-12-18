// SRUI-15: Saved Replies, History & Retention Governance
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  readAdminSupportTicketsCorpus,
  readCompanySupportReactCorpus,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('Suite 1: Saved Replies & Response Template API Client Integration (Module 39)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(staffCorpus.includes('/api/v1/support/saved-replies'), 'Must integrate /api/v1/support/saved-replies');
  assert.ok(staffCorpus.includes('fetchSavedReplies'), 'Must expose fetchSavedReplies');
  assert.ok(staffCorpus.includes('previewSavedReply'), 'Must expose previewSavedReply');
});

test('Suite 2: Template Selection, Contextual Placeholders & Draft Preservation', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(staffCorpus.includes('tab-saved-replies'), 'Must include saved-replies tab');
  assert.ok(staffCorpus.includes('loadSavedRepliesTable'), 'Must render saved replies table');
});

test('Suite 3: Ticket History Presentation & Customer-Visible Boundaries', () => {
  const companyCorpus = readCompanySupportReactCorpus();
  assert.ok(companyCorpus.includes('/timeline'), 'Customer portal must expose customer-safe timeline');
  assert.ok(!companyCorpus.includes('/api/v1/support/saved-replies'), 'Customer portal must not expose staff saved replies');
});

test('Suite 4: Retention Metadata & Governance Controls (Module 40)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(staffCorpus.includes('/retention-policies'), 'Staff portal must integrate retention policies');
  assert.ok(staffCorpus.includes('fetchRetentionPolicies'), 'Must expose fetchRetentionPolicies');
});

test('Suite 5: Scope Boundaries & Staff React Role Integration', () => {
  const agentCorpus = readSupportRoleCorpus('support-agent');
  assert.ok(agentCorpus.includes('/api/v1/support/'), 'React support-agent must bind to /api/v1/support/ APIs');
});
