// SRUI-11: Customer Support UI Integration Governance (React Company Owner + User Help)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { PROJECT_ROOT, readCompanySupportReactCorpus } from './helpers/support-react-contract.mjs';

test('Suite 1: User Help & Support Center UI Integration (frontend/app/user/help/)', () => {
  const helpDir = path.join(PROJECT_ROOT, 'frontend', 'app', 'user', 'help');
  assert.ok(fs.existsSync(path.join(helpDir, 'help.html')), 'help.html must exist');
  assert.ok(fs.existsSync(path.join(helpDir, 'customer-support-portal.api.js')), 'customer-support-portal.api.js must exist');
  assert.ok(fs.existsSync(path.join(helpDir, 'guided-ticket-creation.api.js')), 'guided-ticket-creation.api.js must exist');
  assert.ok(fs.existsSync(path.join(helpDir, 'help.js')), 'help.js must exist');
  const helpApi = fs.readFileSync(path.join(helpDir, 'customer-support-portal.api.js'), 'utf8');
  assert.ok(helpApi.includes('/api/v1/support/'), 'customer-support-portal.api.js must bind to /api/v1/support/ endpoints');
});

test('Suite 2: Company Owner Support React Feature Architecture', () => {
  const ownerPage = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'company-owner', 'pages', 'OwnerSupportPage.tsx');
  const ownerSection = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'company-owner', 'sections', 'OwnerSupportSection.tsx');
  const supportApi = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'common', 'api', 'company-support.api.ts');
  assert.ok(fs.existsSync(ownerPage), 'OwnerSupportPage.tsx must exist');
  assert.ok(fs.existsSync(ownerSection), 'OwnerSupportSection.tsx must exist');
  assert.ok(fs.existsSync(supportApi), 'company-support.api.ts must exist');
});

test('Suite 3: Company Owner Support API Integration (Real Endpoints, No Mock Fallbacks)', () => {
  const corpus = readCompanySupportReactCorpus();
  assert.ok(corpus.includes('/api/v1/support/customer/dashboard'), 'Must call customer dashboard endpoint');
  assert.ok(corpus.includes('/api/v1/support/customer/tickets/search'), 'Must call customer ticket search endpoint');
  assert.ok(corpus.includes('/api/v1/support/ticket-requests/guided-submit'), 'Must call guided-submit endpoint');
  assert.ok(corpus.includes('Idempotency-Key'), 'Must enforce Idempotency-Key on ticket creation');
});

test('Suite 4: Company Owner Support UI Interactive Capabilities', () => {
  const corpus = readCompanySupportReactCorpus();
  assert.ok(corpus.includes('searchTickets'), 'Must implement searchTickets');
  assert.ok(corpus.includes('submitGuidedTicket'), 'Must implement submitGuidedTicket');
  assert.ok(corpus.includes('getTimeline'), 'Must implement getTimeline');
});

test('Suite 5: Confidentiality & Customer Privacy Boundaries', () => {
  const apiCode = fs.readFileSync(
    path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'common', 'api', 'company-support.api.ts'),
    'utf8',
  );
  assert.ok(!apiCode.includes('/internal-notes'), 'Customer/Company API must never access staff /internal-notes');
  assert.ok(!apiCode.includes('/api/v1/support/tickets/agent'), 'Customer/Company API must never access agent-only queue');
});
