import test from 'node:test';
import assert from 'node:assert/strict';

import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import {
    renderCredentialStatusBadge,
    renderCredentialVaultCard
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Secure Credential Vault Frontend Unit & Contract Tests (Module 09)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 09 vault endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.getCredentialMetadata, 'function');
        assert.equal(typeof IntegrationCoreApi.storeCredential, 'function');
        assert.equal(typeof IntegrationCoreApi.rotateCredential, 'function');
        assert.equal(typeof IntegrationCoreApi.revokeCredential, 'function');
        assert.equal(typeof IntegrationCoreApi.deleteCredential, 'function');
        assert.equal(typeof IntegrationCoreApi.reEncryptCredential, 'function');
    });

    await t.test('getCredentialMetadata issues GET to /api/v1/integrations/instances/{id}/credentials', async () => {
        let capturedUrl = null;
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            return { success: true, data: { present: true, status: 'ACTIVE' } };
        };

        try {
            const res = await IntegrationCoreApi.getCredentialMetadata(42);
            assert.equal(capturedUrl, '/api/v1/integrations/instances/42/credentials');
            assert.equal(res.data.status, 'ACTIVE');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('storeCredential sends POST with credentialType and credentials payload', async () => {
        let capturedUrl = null;
        let capturedOpts = null;
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            capturedOpts = options;
            return { success: true, data: { present: true } };
        };

        try {
            await IntegrationCoreApi.storeCredential(101, 'API_KEY', { apiKey: 'secret-token' });
            assert.equal(capturedUrl, '/api/v1/integrations/instances/101/credentials');
            assert.equal(capturedOpts.method, 'POST');
            const parsed = JSON.parse(capturedOpts.body);
            assert.equal(parsed.credentialType, 'API_KEY');
            assert.equal(parsed.credentials.apiKey, 'secret-token');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('rotateCredential sends POST with newCredentials payload', async () => {
        let capturedUrl = null;
        let capturedOpts = null;
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            capturedOpts = options;
            return { success: true };
        };

        try {
            await IntegrationCoreApi.rotateCredential(101, { apiKey: 'new-rotated-token' }, 'API_KEY', 'Quarterly rotation');
            assert.equal(capturedUrl, '/api/v1/integrations/instances/101/credentials/rotate');
            assert.equal(capturedOpts.method, 'POST');
            const parsed = JSON.parse(capturedOpts.body);
            assert.equal(parsed.newCredentials.apiKey, 'new-rotated-token');
            assert.equal(parsed.reason, 'Quarterly rotation');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('deleteCredential issues DELETE to instance credential endpoint', async () => {
        let capturedUrl = null;
        let capturedOpts = null;
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (endpoint, options = {}) => {
            capturedUrl = endpoint;
            capturedOpts = options;
            return { success: true };
        };

        try {
            await IntegrationCoreApi.deleteCredential(101);
            assert.equal(capturedUrl, '/api/v1/integrations/instances/101/credentials');
            assert.equal(capturedOpts.method, 'DELETE');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderCredentialStatusBadge formats all credential states properly', () => {
        assert.match(renderCredentialStatusBadge(null), /NO CREDENTIALS/);
        assert.match(renderCredentialStatusBadge('ACTIVE'), /ACTIVE/);
        assert.match(renderCredentialStatusBadge('EXPIRED'), /EXPIRED/);
        assert.match(renderCredentialStatusBadge('REVOKED'), /REVOKED/);
        assert.match(renderCredentialStatusBadge('INVALID'), /INVALID/);
        assert.match(renderCredentialStatusBadge('ROTATION_REQUIRED'), /ROTATE NEEDED/);
    });

    await t.test('renderCredentialVaultCard renders non-secret metadata safely and never shows raw keys', () => {
        const metadata = {
            present: true,
            credentialType: 'API_KEY',
            status: 'ACTIVE',
            keyVersion: 'v1',
            lastRotatedAt: '2026-10-12T10:00:00Z',
            expiresAt: null
        };

        const html = renderCredentialVaultCard(metadata);
        assert.match(html, /Secure Credential Vault/);
        assert.match(html, /API_KEY/);
        assert.match(html, /AES-256-GCM/);
        assert.match(html, /v1/);
        assert.doesNotMatch(html, /secret/i);
        assert.doesNotMatch(html, /token/i);
    });
});
