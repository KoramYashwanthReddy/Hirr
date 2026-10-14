import test from 'node:test';
import assert from 'node:assert/strict';
import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import { renderStatusBadge, escapeHtml } from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Integration Lifecycle & Details Frontend Unit & Contract Tests (Module 07)', async (t) => {

    await t.test('IntegrationCoreApi provides all Module 07 lifecycle management endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.getInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.updateInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.validateInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.disconnectInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.enableInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.disableInstance, 'function');
        assert.equal(typeof IntegrationCoreApi.decommissionInstance, 'function');
    });

    await t.test('validateInstance issues POST to /api/v1/integrations/instances/{id}/validate', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                instanceId: 42,
                successful: false,
                healthStatus: 'UNKNOWN',
                statusMessage: 'Adapter not implemented for provider GITHUB. (Module 08 dependency)'
            };
        };

        try {
            const res = await IntegrationCoreApi.validateInstance(42);
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/validate');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.successful, false);
            assert.equal(res.healthStatus, 'UNKNOWN');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('disconnectInstance sends POST to /api/v1/integrations/instances/{id}/disconnect with payload', async () => {
        let capturedUrl = null;
        let capturedMethod = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            capturedBody = JSON.parse(options.body);
            return {
                id: 42,
                lifecycleState: 'DISCONNECTED',
                healthStatus: 'UNKNOWN'
            };
        };

        try {
            const res = await IntegrationCoreApi.disconnectInstance(42, {
                reason: 'Tenant migration',
                revokeExternalAuthorization: true
            });
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/disconnect');
            assert.equal(capturedMethod, 'POST');
            assert.equal(capturedBody.reason, 'Tenant migration');
            assert.equal(capturedBody.revokeExternalAuthorization, true);
            assert.equal(res.lifecycleState, 'DISCONNECTED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('enableInstance issues POST to /api/v1/integrations/instances/{id}/enable', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                id: 42,
                lifecycleState: 'CONNECTED',
                enabled: true
            };
        };

        try {
            const res = await IntegrationCoreApi.enableInstance(42);
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/enable');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.enabled, true);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('disableInstance sends POST to /api/v1/integrations/instances/{id}/disable with reason parameter', async () => {
        let capturedUrl = null;
        let capturedMethod = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            return {
                id: 42,
                lifecycleState: 'DISABLED',
                enabled: false
            };
        };

        try {
            const res = await IntegrationCoreApi.disableInstance(42, 'Maintenance mode');
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/disable?reason=Maintenance%20mode');
            assert.equal(capturedMethod, 'POST');
            assert.equal(res.lifecycleState, 'DISABLED');
            assert.equal(res.enabled, false);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('decommissionInstance issues POST to /api/v1/integrations/instances/{id}/decommission', async () => {
        let capturedUrl = null;
        let capturedMethod = null;
        let capturedBody = null;

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options = {}) => {
            capturedUrl = url;
            capturedMethod = options.method || 'GET';
            capturedBody = JSON.parse(options.body);
            return {
                id: 42,
                lifecycleState: 'DECOMMISSIONED',
                decommissionReason: 'Vendor contract expired'
            };
        };

        try {
            const res = await IntegrationCoreApi.decommissionInstance(42, 'Vendor contract expired');
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/decommission');
            assert.equal(capturedMethod, 'POST');
            assert.equal(capturedBody.reason, 'Vendor contract expired');
            assert.equal(res.lifecycleState, 'DECOMMISSIONED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderStatusBadge handles DECOMMISSIONED state properly', () => {
        const html = renderStatusBadge('DECOMMISSIONED', 'Decommissioned by Admin');
        assert.ok(html.includes('ir-badge-status-DECOMMISSIONED'));
        assert.ok(html.includes('DECOMMISSIONED'));
        assert.ok(html.includes('Decommissioned by Admin'));
    });

    await t.test('escapeHtml prevents XSS injection in badge attributes and labels', () => {
        const xssPayload = '<script>alert("xss")</script>';
        const escaped = escapeHtml(xssPayload);
        assert.ok(!escaped.includes('<script>'));
        assert.ok(escaped.includes('&lt;script&gt;'));
    });
});
