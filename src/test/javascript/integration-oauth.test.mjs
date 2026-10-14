import test from 'node:test';
import assert from 'node:assert/strict';

import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import {
    renderExternalAccountStatusBadge,
    renderExternalAccountCard
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('OAuth 2.0 and External Account Connections Frontend Tests (Module 10)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 10 OAuth endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.initiateOAuth, 'function');
        assert.equal(typeof IntegrationCoreApi.handleOAuthCallback, 'function');
        assert.equal(typeof IntegrationCoreApi.getOAuthAccount, 'function');
        assert.equal(typeof IntegrationCoreApi.refreshOAuthTokens, 'function');
        assert.equal(typeof IntegrationCoreApi.reauthorizeOAuth, 'function');
        assert.equal(typeof IntegrationCoreApi.disconnectOAuthAccount, 'function');
    });

    await t.test('initiateOAuth sends POST to /api/v1/integrations/oauth/initiate', async () => {
        let capturedUrl = null;
        let capturedBody = null;
        const origRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            capturedBody = JSON.parse(options.body || '{}');
            return { success: true, data: { transactionId: 'tx-1', state: 'state-123' } };
        };

        try {
            const res = await IntegrationCoreApi.initiateOAuth({
                providerId: 'github',
                instanceId: 42
            });
            assert.equal(capturedUrl, '/api/v1/integrations/oauth/initiate');
            assert.equal(capturedBody.providerId, 'github');
            assert.equal(capturedBody.instanceId, 42);
            assert.equal(res.success, true);
        } finally {
            IntegrationCoreApi.request = origRequest;
        }
    });

    await t.test('getOAuthAccount issues GET to /api/v1/integrations/oauth/instances/{id}/account', async () => {
        let capturedUrl = null;
        const origRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint) => {
            capturedUrl = endpoint;
            return { success: true, data: { externalAccountId: 'octocat' } };
        };

        try {
            await IntegrationCoreApi.getOAuthAccount(15);
            assert.equal(capturedUrl, '/api/v1/integrations/oauth/instances/15/account');
        } finally {
            IntegrationCoreApi.request = origRequest;
        }
    });

    await t.test('refreshOAuthTokens issues POST to refresh endpoint', async () => {
        let capturedUrl = null;
        let capturedMethod = null;
        const origRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            capturedMethod = options.method;
            return { success: true };
        };

        try {
            await IntegrationCoreApi.refreshOAuthTokens(88);
            assert.equal(capturedUrl, '/api/v1/integrations/oauth/instances/88/refresh');
            assert.equal(capturedMethod, 'POST');
        } finally {
            IntegrationCoreApi.request = origRequest;
        }
    });

    await t.test('disconnectOAuthAccount issues POST with reason query parameter', async () => {
        let capturedUrl = null;
        const origRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint) => {
            capturedUrl = endpoint;
            return { success: true };
        };

        try {
            await IntegrationCoreApi.disconnectOAuthAccount(99, 'User changed mind');
            assert.equal(capturedUrl, '/api/v1/integrations/oauth/instances/99/disconnect?reason=User%20changed%20mind');
        } finally {
            IntegrationCoreApi.request = origRequest;
        }
    });

    await t.test('renderExternalAccountStatusBadge renders correct labels and accessible status', () => {
        const connected = renderExternalAccountStatusBadge('CONNECTED');
        assert.match(connected, /CONNECTED/);
        assert.match(connected, /role="status"/);

        const reauth = renderExternalAccountStatusBadge('REAUTHORIZATION_REQUIRED');
        assert.match(reauth, /REAUTH REQUIRED/);

        const disc = renderExternalAccountStatusBadge('DISCONNECTED');
        assert.match(disc, /DISCONNECTED/);

        const revoked = renderExternalAccountStatusBadge('REVOKED');
        assert.match(revoked, /REVOKED/);

        const empty = renderExternalAccountStatusBadge(null);
        assert.match(empty, /NOT CONNECTED/);
    });

    await t.test('renderExternalAccountCard renders non-secret account metadata safely without raw tokens', () => {
        const cardHtml = renderExternalAccountCard({
            instanceId: 42,
            providerId: 'github',
            externalAccountId: 'gh-usr-987',
            displayName: 'octocat-engineer',
            email: 'octocat@github.com',
            grantedScopes: 'read:user repo',
            status: 'CONNECTED',
            connectedAt: '2026-10-12T10:00:00Z',
            tokenExpiresAt: '2026-10-12T18:00:00Z'
        });

        assert.match(cardHtml, /octocat-engineer/);
        assert.match(cardHtml, /octocat@github\.com/);
        assert.match(cardHtml, /gh-usr-987/);
        assert.match(cardHtml, /read:user repo/);
        assert.match(cardHtml, /CONNECTED/);

        // Security check: Raw tokens must never be present in UI card
        assert.doesNotMatch(cardHtml, /accessToken/i);
        assert.doesNotMatch(cardHtml, /refreshToken/i);
    });
});
