// SRUI-12: Ticket Lifecycle & Customer Tracking Governance (React Company Support)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { PROJECT_ROOT, readCompanySupportReactCorpus } from './helpers/support-react-contract.mjs';

test('Suite 1: Ticket List, Pagination & Sorting Integration', () => {
  const corpus = readCompanySupportReactCorpus();
  assert.ok(corpus.includes('searchTickets'), 'Must provide paginated searchTickets');
  assert.ok(corpus.includes('page'), 'Must support pagination parameter');
  assert.ok(corpus.includes('size'), 'Must support page size parameter');
  assert.ok(corpus.includes('/api/v1/support/customer/tickets/search'), 'Must bind to customer ticket search');
});

test('Suite 2: Ticket Detail, Resolution Details & Customer-Safe Activity', () => {
  const corpus = readCompanySupportReactCorpus();
  assert.ok(corpus.includes('/timeline'), 'Must fetch customer-safe ticket timeline');
  assert.ok(corpus.includes('/feedback/eligibility'), 'Must check feedback eligibility');
  assert.ok(corpus.includes('/feedback'), 'Must support CSAT feedback submission');
});

test('Suite 3: Ticket Lifecycle State Machine & Mutation Actions', () => {
  const corpus = readCompanySupportReactCorpus();
  assert.ok(corpus.includes('submitGuidedTicket'), 'Must support guided ticket submission');
  assert.ok(corpus.includes('postMessage'), 'Must support posting customer messages');
  assert.ok(corpus.includes('uploadAttachment'), 'Must support attachment upload');
});

test('Suite 4: Company Context Isolation & Stale Data Guard', () => {
  const apiCode = fs.readFileSync(
    path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'common', 'api', 'company-support.api.ts'),
    'utf8',
  );
  assert.ok(apiCode.includes('resolveActiveCompanyId'), 'Must resolve active company context for tenant isolation');
  assert.ok(apiCode.includes('companyId'), 'Must scope customer dashboard/search requests by companyId');
});

test('Suite 5: React Company Support Architecture Boundaries', () => {
  const pagePath = path.join(PROJECT_ROOT, 'frontend', 'src', 'features', 'roles', 'company-roles', 'company-owner', 'pages', 'OwnerSupportPage.tsx');
  assert.ok(fs.existsSync(pagePath), 'OwnerSupportPage.tsx must exist');
  const routes = fs.readFileSync(path.join(PROJECT_ROOT, 'frontend', 'src', 'app', 'routes.tsx'), 'utf8');
  assert.ok(routes.includes('OwnerSupportPage'), 'routes.tsx must mount OwnerSupportPage');
});
