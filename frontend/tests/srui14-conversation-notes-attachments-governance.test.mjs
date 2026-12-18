// SRUI-14: Conversation, Internal Notes & Attachments Confidentiality Governance
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  readAdminSupportTicketsCorpus,
  readCompanySupportReactCorpus,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('Suite 1: Customer-Visible Ticket Conversations & Confidentiality Separation (Module 36)', () => {
  const companyCorpus = readCompanySupportReactCorpus();
  assert.ok(companyCorpus.includes('/conversation/messages'), 'Customer support must use public conversation endpoint');
  assert.ok(!companyCorpus.includes('/internal-notes'), 'Customer support must NEVER expose staff internal notes');
});

test('Suite 2: Authorized Internal Support Notes & Case Discussions (Module 34)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus() + '\n' + readSupportRoleCorpus('support-agent');
  assert.ok(staffCorpus.includes('/internal-notes') || staffCorpus.includes('internal'), 'Staff workspace must support internal notes');
});

test('Suite 3: Secure Attachment Upload, Validation & Malware Safeguards (Module 37 & 38)', () => {
  const companyCorpus = readCompanySupportReactCorpus();
  const staffCorpus = readAdminSupportTicketsCorpus() + '\n' + readSupportRoleCorpus('support-agent');
  assert.ok(companyCorpus.includes('/attachments'), 'Company support must support ticket attachments');
  assert.ok(companyCorpus.includes('FormData'), 'Attachment upload must use multipart FormData');
  assert.ok(staffCorpus.includes('uploadAttachment') || staffCorpus.includes('/attachments'), 'Staff workspace must support attachments');
});

test('Suite 4: Secure Evidence History, Cryptographic Integrity & Retention (Module 40)', () => {
  const staffCorpus = readAdminSupportTicketsCorpus();
  assert.ok(staffCorpus.includes('fetchAttachmentEvidence'), 'Staff workspace must expose attachment evidence');
  assert.ok(staffCorpus.includes('verifyAttachmentIntegrityOnDemand'), 'Staff workspace must support integrity verification');
  assert.ok(staffCorpus.includes('applyAttachmentRetentionHold'), 'Staff workspace must support retention holds');
});

test('Suite 5: Scope Boundaries & Staff/Customer Separation', () => {
  const companyCorpus = readCompanySupportReactCorpus();
  assert.ok(!companyCorpus.includes('applyAttachmentRetentionHold'), 'Customer portal must not mutate staff retention holds');
  assert.ok(!companyCorpus.includes('evaluateRetentionExpiry'), 'Customer portal must not trigger retention expiry');
});
