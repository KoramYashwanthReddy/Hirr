import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 26: Customer Support Portal Frontend Governance Tests', () => {
    const catalogPath = path.resolve('src/main/resources/architecture/customer-support-portal-catalog.json');
    const helpHtmlPath = path.resolve('frontend/app/user/help/help.html');
    const helpJsPath = path.resolve('frontend/app/user/help/help.js');
    const apiClientPath = path.resolve('frontend/app/user/help/customer-support-portal.api.js');

    it('should have a valid architectural catalog defining customer support portal invariants', () => {
        assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');
        const raw = fs.readFileSync(catalogPath, 'utf-8');
        const catalog = JSON.parse(raw);
        assert.equal(catalog.module, 'MODULE_26');
        assert.equal(catalog.phase, 'PHASE_6_CUSTOMER_SUPPORT_EXPERIENCE');
        assert.ok(Array.isArray(catalog.dashboardMetrics), 'dashboardMetrics must be an array');
        assert.ok(catalog.dashboardMetrics.some(m => m.metric === 'awaitingCustomerAction'));
        assert.ok(catalog.attentionCriteria.primaryStatus === 'WAITING_FOR_CUSTOMER');
    });

    it('should have customer support portal API client with required endpoints', () => {
        assert.ok(fs.existsSync(apiClientPath), 'API client must exist');
        const clientCode = fs.readFileSync(apiClientPath, 'utf-8');
        assert.ok(clientCode.includes('/api/v1/support/customer/dashboard'), 'Must call customer dashboard');
        assert.ok(clientCode.includes('/api/v1/support/customer/dashboard/summary'), 'Must call summary');
        assert.ok(clientCode.includes('/api/v1/support/customer/dashboard/attention-required'), 'Must call attention-required');
        assert.ok(clientCode.includes('/api/v1/support/tickets'), 'Must integrate ticket submission');
    });

    it('should have help.html structured with metrics, attention banner, filter tabs, and activity stream', () => {
        assert.ok(fs.existsSync(helpHtmlPath), 'help.html must exist');
        const html = fs.readFileSync(helpHtmlPath, 'utf-8');
        assert.ok(html.includes('id="customer-support-dashboard-section"'), 'Dashboard section must exist');
        assert.ok(html.includes('id="hlp-metrics-cards-grid"'), 'Metrics cards grid must exist');
        assert.ok(html.includes('id="metric-awaiting-tickets"'), 'Awaiting action metric must exist');
        assert.ok(html.includes('id="hlp-attention-required-container"'), 'Attention required container must exist');
        assert.ok(html.includes('id="hlp-company-context-select"'), 'Tenant company context dropdown must exist');
        assert.ok(html.includes('id="hlp-activity-stream-container"'), 'Activity stream container must exist');
    });

    it('should have help.js integrating API, sanitization, and fallback support', () => {
        assert.ok(fs.existsSync(helpJsPath), 'help.js must exist');
        const js = fs.readFileSync(helpJsPath, 'utf-8');
        assert.ok(js.includes('fetchCustomerDashboard'), 'Must import fetchCustomerDashboard');
        assert.ok(js.includes('renderDashboard'), 'Must render dashboard');
        assert.ok(js.includes('renderActivityStream'), 'Must render activity stream');
        assert.ok(js.includes('escapeHtml'), 'Must escape HTML to prevent XSS');
        assert.ok(js.includes('renderFallbackDashboard'), 'Must have fallback rendering');
    });
});

