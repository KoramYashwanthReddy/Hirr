import { test, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 28: Customer Ticket Tracking, Search, Filtering & History Governance Tests', () => {

    it('Architectural catalog customer-ticket-tracking-catalog.json exists and defines required policies', () => {
        const catalogPath = path.join(projectRoot, 'src', 'main', 'resources', 'architecture', 'customer-ticket-tracking-catalog.json');
        assert.ok(fs.existsSync(catalogPath), `Catalog not found at ${catalogPath}`);

        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.strictEqual(catalog.module, 'MODULE_28');
        assert.strictEqual(catalog.phase, 'PHASE_6_CUSTOMER_SUPPORT_EXPERIENCE');
        assert.ok(catalog.searchPolicy, 'Must define searchPolicy');
        assert.ok(catalog.filteringPolicy, 'Must define filteringPolicy');
        assert.ok(catalog.conversationIntegration, 'Must define conversationIntegration');
        assert.ok(catalog.apiEndpoints && catalog.apiEndpoints.length >= 2, 'Must define apiEndpoints');
    });

    it('customer-support-portal.api.js exports searchCustomerTickets and fetchTicketTimeline', () => {
        const apiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'customer-support-portal.api.js');
        assert.ok(fs.existsSync(apiPath), `API file not found at ${apiPath}`);

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('export async function searchCustomerTickets('), 'searchCustomerTickets export missing');
        assert.ok(content.includes('export async function fetchTicketTimeline('), 'fetchTicketTimeline export missing');
        assert.ok(content.includes('/api/v1/support/customer/tickets/search'), 'search endpoint URI missing');
        assert.ok(content.includes('/api/v1/support/customer/tickets/'), 'timeline endpoint URI missing');
    });

    it('help.html contains Module 28 search bar, filter controls, pagination, and timeline modal', () => {
        const htmlPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.html');
        assert.ok(fs.existsSync(htmlPath), `HTML file not found at ${htmlPath}`);

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('id="hlp-ticket-search-input"'), 'Search input missing');
        assert.ok(html.includes('id="hlp-ticket-priority-filter"'), 'Priority filter missing');
        assert.ok(html.includes('id="hlp-ticket-sort-filter"'), 'Sort filter missing');
        assert.ok(html.includes('id="hlp-ticket-search-btn"'), 'Search button missing');
        assert.ok(html.includes('id="hlp-ticket-reset-btn"'), 'Reset button missing');
        assert.ok(html.includes('id="hlp-tickets-pagination"'), 'Pagination container missing');
        assert.ok(html.includes('id="hlp-page-prev-btn"'), 'Prev button missing');
        assert.ok(html.includes('id="hlp-page-next-btn"'), 'Next button missing');
        assert.ok(html.includes('id="hlp-timeline-modal"'), 'Timeline modal missing');
        assert.ok(html.includes('id="timeline-events-container"'), 'Timeline events container missing');
    });

    it('help.js implements executeCustomerTicketSearch, openTicketTimelineViewer, and toolbar listeners', () => {
        const jsPath = path.join(projectRoot, 'frontend', 'app', 'user', 'help', 'help.js');
        assert.ok(fs.existsSync(jsPath), `help.js not found at ${jsPath}`);

        const js = fs.readFileSync(jsPath, 'utf8');
        assert.ok(js.includes('executeCustomerTicketSearch('), 'executeCustomerTicketSearch function missing');
        assert.ok(js.includes('openTicketTimelineViewer('), 'openTicketTimelineViewer function missing');
        assert.ok(js.includes('searchCustomerTickets'), 'searchCustomerTickets integration missing');
        assert.ok(js.includes('fetchTicketTimeline'), 'fetchTicketTimeline integration missing');
        assert.ok(js.includes('hlp-ticket-search-btn'), 'Search button listener missing');
        assert.ok(js.includes('hlp-ticket-reset-btn'), 'Reset button listener missing');
        assert.ok(js.includes('hlp-page-prev-btn'), 'Previous page button listener missing');
        assert.ok(js.includes('hlp-page-next-btn'), 'Next page button listener missing');
    });
});
