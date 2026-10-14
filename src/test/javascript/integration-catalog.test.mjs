import test from 'node:test';
import assert from 'node:assert/strict';

import {
    renderProviderCard,
    renderEmptyState,
    renderLoadingSkeleton,
    renderPagination,
    escapeHtml
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Integration Catalog UI Components Suite (Module 05)', async (t) => {

    await t.test('renderProviderCard displays honest connection badge when adapterImplemented is false', () => {
        const provider = {
            id: 1,
            providerKey: 'slack',
            name: 'Slack Workspace',
            description: 'Send hiring alerts',
            category: 'COMMUNICATIONS',
            authType: 'OAUTH2',
            supportedScopes: ['PLATFORM', 'COMPANY'],
            supportedCapabilities: ['VIEW_CATALOG', 'CONNECT_ACCOUNT'],
            status: 'ACTIVE',
            adapterImplemented: false,
            connectionSupported: false
        };

        const html = renderProviderCard(provider);
        assert.ok(html.includes('Catalog Reference &bull; Adapter Planned'), 'Should display honest adapter planned notice');
        assert.ok(!html.includes('Ready to Connect'), 'Must not claim ready to connect when adapter is not implemented');
        assert.ok(html.includes('Slack Workspace'), 'Displays display name');
        assert.ok(html.includes('slack'), 'Displays provider key');
        assert.ok(html.includes('btn-provider-details'), 'Includes details action button');
    });

    await t.test('renderProviderCard displays ready to connect badge only when connectionSupported is true', () => {
        const provider = {
            id: 2,
            providerKey: 'custom-webhook',
            name: 'Custom Webhook Gateway',
            description: 'Webhook dispatcher',
            category: 'PRODUCTIVITY',
            authType: 'API_KEY',
            supportedScopes: ['COMPANY'],
            status: 'ACTIVE',
            adapterImplemented: true,
            connectionSupported: true
        };

        const html = renderProviderCard(provider);
        assert.ok(html.includes('Ready to Connect'), 'Displays Ready to Connect badge');
        assert.ok(!html.includes('Adapter Planned'), 'Should not show adapter planned badge');
    });

    await t.test('renderProviderCard displays lifecycle warning badges for DEPRECATED, DRAFT, and DISABLED', () => {
        const deprecatedProv = {
            providerKey: 'legacy-service',
            name: 'Legacy Service',
            status: 'DEPRECATED',
            connectionSupported: false
        };
        const deprecatedHtml = renderProviderCard(deprecatedProv);
        assert.ok(deprecatedHtml.includes('Deprecated: Not recommended for new connections'), 'Shows deprecation warning');

        const draftProv = {
            providerKey: 'beta-tool',
            name: 'Beta Tool',
            status: 'DRAFT',
            connectionSupported: false
        };
        const draftHtml = renderProviderCard(draftProv);
        assert.ok(draftHtml.includes('Draft: Platform Admin preview only'), 'Shows draft indicator');

        const disabledProv = {
            providerKey: 'disabled-tool',
            name: 'Disabled Tool',
            status: 'DISABLED',
            connectionSupported: false
        };
        const disabledHtml = renderProviderCard(disabledProv);
        assert.ok(disabledHtml.includes('Disabled: Unavailable for new connections'), 'Shows disabled indicator');
    });

    await t.test('renderProviderCard renders admin Edit button only when canManageCatalog is true', () => {
        const provider = {
            providerKey: 'google-calendar',
            name: 'Google Calendar',
            status: 'ACTIVE'
        };

        const userHtml = renderProviderCard(provider, { canManageCatalog: false });
        assert.ok(!userHtml.includes('btn-edit-provider'), 'Ordinary users must not see edit button');

        const adminHtml = renderProviderCard(provider, { canManageCatalog: true });
        assert.ok(adminHtml.includes('btn-edit-provider'), 'Platform admins must see edit button');
    });

    await t.test('renderPagination generates accessible pagination controls', () => {
        const paginationHtml = renderPagination({
            currentPage: 2,
            totalPages: 5,
            totalItems: 48,
            pageSize: 10
        });

        assert.ok(paginationHtml.includes('Page 2 of 5'), 'Renders current and total pages');
        assert.ok(paginationHtml.includes('48 items'), 'Renders total items count');
        assert.ok(paginationHtml.includes('id="btnPagePrev"'), 'Renders prev button');
        assert.ok(paginationHtml.includes('id="btnPageNext"'), 'Renders next button');
    });

    await t.test('escapeHtml prevents XSS injection across provider fields', () => {
        const malicious = '<script>alert("xss")</script>';
        const escaped = escapeHtml(malicious);
        assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;');
    });
});
