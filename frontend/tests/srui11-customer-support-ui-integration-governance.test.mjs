/**
 * SRUI-11: Existing Customer Support Features: User & Company Role UI Integration Governance Test
 * Validates real API integration for candidate users and company-associated users,
 * elimination of mock fallbacks, enforcement of company-scoped ticket filtering,
 * strict four-file rule compliance in company-owner/tickets, and confidentiality boundary protections.
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-11 Customer Support Features: User & Company Role UI Integration Governance', () => {

  const userHelpHtmlPath = path.resolve('frontend/app/user/help/help.html');
  const userHelpJsPath = path.resolve('frontend/app/user/help/help.js');
  const userPortalApiPath = path.resolve('frontend/app/user/help/customer-support-portal.api.js');
  const userGuidedApiPath = path.resolve('frontend/app/user/help/guided-ticket-creation.api.js');

  const coTicketsDir = path.resolve('frontend/app/company-owner/tickets');
  const coTicketsHtmlPath = path.resolve(coTicketsDir, 'tickets.html');
  const coTicketsJsPath = path.resolve(coTicketsDir, 'tickets.js');
  const coTicketsApiPath = path.resolve(coTicketsDir, 'tickets.api.js');
  const coTicketsCssPath = path.resolve(coTicketsDir, 'tickets.css');

  it('Suite 1: User Help & Support Center UI Integration (frontend/app/user/help/)', () => {
    assert.strictEqual(fs.existsSync(userHelpHtmlPath), true, 'help.html must exist');
    assert.strictEqual(fs.existsSync(userHelpJsPath), true, 'help.js must exist');
    assert.strictEqual(fs.existsSync(userPortalApiPath), true, 'customer-support-portal.api.js must exist');
    assert.strictEqual(fs.existsSync(userGuidedApiPath), true, 'guided-ticket-creation.api.js must exist');

    const helpHtml = fs.readFileSync(userHelpHtmlPath, 'utf8');
    assert.ok(helpHtml.includes('id="hlp-tickets-container"'), 'help.html must define tickets container');
    assert.ok(helpHtml.includes('id="hlp-timeline-modal"'), 'help.html must define timeline modal');
    assert.ok(helpHtml.includes('id="hlp-ticket-modal"'), 'help.html must define guided ticket modal');
    assert.ok(helpHtml.includes('id="hlp-conversation-section"'), 'help.html must define conversation section');
    assert.ok(helpHtml.includes('id="form-customer-post-message"'), 'help.html must define message post form');
    assert.ok(helpHtml.includes('id="hlp-preferences-modal"'), 'help.html must define preferences modal');

    const helpJs = fs.readFileSync(userHelpJsPath, 'utf8');
    assert.ok(helpJs.includes('openTicketTimelineViewer'), 'help.js must implement openTicketTimelineViewer');
    assert.ok(helpJs.includes('fetchCustomerDashboard'), 'help.js must fetch customer dashboard');
    assert.ok(helpJs.includes('searchCustomerTickets'), 'help.js must search customer tickets');
    assert.ok(helpJs.includes('postTicketMessage'), 'help.js must post customer messages');

    const portalApi = fs.readFileSync(userPortalApiPath, 'utf8');
    assert.ok(portalApi.includes('/api/v1/support/customer/dashboard'), 'Must call /api/v1/support/customer/dashboard');
    assert.ok(portalApi.includes('/api/v1/support/customer/tickets/search'), 'Must call /api/v1/support/customer/tickets/search');
    assert.ok(portalApi.includes('/api/v1/support/tickets'), 'Must integrate ticket endpoints');
    assert.ok(portalApi.includes('/api/v1/support/preferences'), 'Must integrate preferences endpoints');
  });

  it('Suite 2: Company Owner Tickets Four-File Rule Compliance', () => {
    assert.strictEqual(fs.existsSync(coTicketsDir), true, 'company-owner/tickets directory must exist');
    const files = fs.readdirSync(coTicketsDir);

    const expectedFiles = ['tickets.api.js', 'tickets.css', 'tickets.html', 'tickets.js'];
    assert.deepStrictEqual(files.sort(), expectedFiles.sort(), 'company-owner/tickets must strictly contain only the 4 canonical files');
  });

  it('Suite 3: Company Owner Tickets API Integration (Real Endpoints, No Mock Fallbacks)', () => {
    const apiCode = fs.readFileSync(coTicketsApiPath, 'utf8');

    // Must call real backend endpoints
    assert.ok(apiCode.includes('/api/v1/support/customer/tickets'), 'Must call real customer tickets endpoint');
    assert.ok(apiCode.includes('/api/v1/support/customer/dashboard/summary'), 'Must call real dashboard summary endpoint');
    assert.ok(apiCode.includes('/api/v1/support/customer/tickets/search'), 'Must call real ticket search endpoint');
    assert.ok(apiCode.includes('/api/v1/support/tickets/'), 'Must call support ticket endpoints');
    assert.ok(apiCode.includes('/api/v1/support/ticket-requests/guided-submit'), 'Must call guided submit endpoint');

    // Must NOT contain fake mock fallback tickets
    assert.ok(!apiCode.includes('TCK-8812'), 'Must not contain fake ticket TCK-8812');
    assert.ok(!apiCode.includes('TCK-8740'), 'Must not contain fake ticket TCK-8740');
  });

  it('Suite 4: Company Owner Tickets JS & HTML Dynamic Rendering', () => {
    const htmlCode = fs.readFileSync(coTicketsHtmlPath, 'utf8');
    const jsCode = fs.readFileSync(coTicketsJsPath, 'utf8');

    // HTML must have dynamic metric IDs
    assert.ok(htmlCode.includes('id="co-metric-total"'), 'Must define co-metric-total');
    assert.ok(htmlCode.includes('id="co-metric-open"'), 'Must define co-metric-open');
    assert.ok(htmlCode.includes('id="co-metric-resolved"'), 'Must define co-metric-resolved');
    assert.ok(htmlCode.includes('id="co-metric-waiting"'), 'Must define co-metric-waiting');
    assert.ok(htmlCode.includes('id="co-metric-sla"'), 'Must define co-metric-sla');

    // HTML must have create ticket modal
    assert.ok(htmlCode.includes('id="co-create-ticket-modal"'), 'Must define co-create-ticket-modal');
    assert.ok(htmlCode.includes('id="co-create-ticket-form"'), 'Must define co-create-ticket-form');
    assert.ok(htmlCode.includes('id="co-btn-submit-ticket"'), 'Must define co-btn-submit-ticket');

    // JS must not contain hardcoded TICKETS_DATA_MAP
    assert.ok(!jsCode.includes('TICKETS_DATA_MAP'), 'Must not define static TICKETS_DATA_MAP');
    assert.ok(!jsCode.includes('prompt('), 'Must not use browser prompt for ticket creation');

    // JS must implement real sync methods
    assert.ok(jsCode.includes('loadTickets'), 'Must implement loadTickets');
    assert.ok(jsCode.includes('loadSummaryMetrics'), 'Must implement loadSummaryMetrics');
    assert.ok(jsCode.includes('selectTicket'), 'Must implement selectTicket');
    assert.ok(jsCode.includes('setupReplySender'), 'Must implement setupReplySender');
    assert.ok(jsCode.includes('setupCreateModal'), 'Must implement setupCreateModal');
    assert.ok(jsCode.includes('getActiveCompanyId'), 'Must implement getActiveCompanyId');
  });

  it('Suite 5: Confidentiality & Customer Privacy Boundaries', () => {
    const coHtml = fs.readFileSync(coTicketsHtmlPath, 'utf8');
    const userHtml = fs.readFileSync(userHelpHtmlPath, 'utf8');

    // Internal notes must NEVER be exposed or offered to customers or company owners
    assert.ok(!coHtml.includes('Shift+Tab to switch to Internal Note'), 'Must eliminate internal note prompt in company-owner');
    assert.ok(!coHtml.includes('internal-notes'), 'Must not expose internal-notes in company-owner HTML');
    assert.ok(!userHtml.includes('internal-notes'), 'Must not expose internal-notes in user help HTML');
  });
});

