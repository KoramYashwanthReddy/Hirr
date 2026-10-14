import test from 'node:test';
import assert from 'node:assert/strict';
import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import { renderCapabilitiesChips, escapeHtml } from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Provider Adapter Framework Frontend Unit & Contract Tests (Module 08)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 08 adapter endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.getAdapters, 'function');
        assert.equal(typeof IntegrationCoreApi.getAdapterMetadata, 'function');
        assert.equal(typeof IntegrationCoreApi.validateAdapterConfig, 'function');
        assert.equal(typeof IntegrationCoreApi.testAdapterConnectivity, 'function');
    });

    await t.test('getAdapters issues GET to /api/v1/integrations/adapters', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return [
                { providerId: 'slack', name: 'Slack Workspace' },
                { providerId: 'greenhouse-ats', name: 'Greenhouse ATS' }
            ];
        };

        try {
            const res = await IntegrationCoreApi.getAdapters();
            assert.equal(capturedUrl, '/api/v1/integrations/adapters');
            assert.equal(capturedMethod, 'GET');
            assert.equal(res.length, 2);
            assert.equal(res[0].providerId, 'slack');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('getAdapterMetadata issues GET to /api/v1/integrations/adapters/{providerId}', async () => {
        let capturedUrl = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url) => {
            capturedUrl = url;
            return {
                providerId: 'slack',
                name: 'Slack Notifications',
                supportedCapabilities: ['TEST_CONNECTION', 'DISCONNECT']
            };
        };

        try {
            const res = await IntegrationCoreApi.getAdapterMetadata('slack');
            assert.equal(capturedUrl, '/api/v1/integrations/adapters/slack');
            assert.equal(res.providerId, 'slack');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('validateAdapterConfig sends POST to /api/v1/integrations/adapters/{providerId}/validate-config', async () => {
        let capturedUrl = null;
        let capturedMethod = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            capturedBody = JSON.parse(options.body);
            return {
                valid: true,
                errors: []
            };
        };

        try {
            const res = await IntegrationCoreApi.validateAdapterConfig('slack', { defaultChannel: '#alerts' });
            assert.equal(capturedUrl, '/api/v1/integrations/adapters/slack/validate-config');
            assert.equal(capturedMethod, 'POST');
            assert.equal(capturedBody.defaultChannel, '#alerts');
            assert.equal(res.valid, true);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('testAdapterConnectivity issues POST with test payload', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                successful: true,
                healthStatus: 'HEALTHY',
                statusMessage: 'Connection OK'
            };
        };

        try {
            const res = await IntegrationCoreApi.testAdapterConnectivity('slack', { webhookUrl: 'https://hooks.slack.com/...' });
            assert.equal(capturedUrl, '/api/v1/integrations/adapters/slack/test-connectivity');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.successful, true);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderCapabilitiesChips renders accessible tags for capabilities', () => {
        const html = renderCapabilitiesChips(['TEST_CONNECTION', 'DISCONNECT']);
        assert.ok(html.includes('TEST CONNECTION'));
        assert.ok(html.includes('DISCONNECT'));
        assert.ok(html.includes('ir-badge-capability'));
    });

    await t.test('renderCapabilitiesChips sanitizes malicious strings to prevent XSS', () => {
        const payload = '<script>alert(1)</script>';
        const html = renderCapabilitiesChips([payload]);
        assert.ok(!html.includes('<script>'));
        assert.ok(html.includes('&lt;script&gt;'));
    });
});
