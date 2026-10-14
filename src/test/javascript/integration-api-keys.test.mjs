import test from 'node:test';
import assert from 'node:assert/strict';

import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import {
    renderApiKeyStatusBadge,
    renderApiKeyCard
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Platform API Key Management Frontend Tests (Module 11)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 11 API Key management endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.createApiKey, 'function');
        assert.equal(typeof IntegrationCoreApi.listApiKeys, 'function');
        assert.equal(typeof IntegrationCoreApi.getApiKey, 'function');
        assert.equal(typeof IntegrationCoreApi.updateApiKey, 'function');
        assert.equal(typeof IntegrationCoreApi.rotateApiKey, 'function');
        assert.equal(typeof IntegrationCoreApi.revokeApiKey, 'function');
    });

    await t.test('createApiKey sends POST to /api/v1/integrations/api-keys', async () => {
        let calledUrl = '';
        let calledOptions = {};

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { rawApiKey: 'hyrr_live_abc123_xyz' } };
        };

        try {
            const payload = {
                name: 'Production Key',
                ownershipScope: 'COMPANY',
                scopes: ['READ_JOBS']
            };
            const result = await IntegrationCoreApi.createApiKey(payload);
            assert.equal(calledUrl, '/api/v1/integrations/api-keys');
            assert.equal(calledOptions.method, 'POST');
            assert.deepEqual(JSON.parse(calledOptions.body), payload);
            assert.equal(result.data.rawApiKey, 'hyrr_live_abc123_xyz');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('listApiKeys passes query parameters and pagination', async () => {
        let calledUrl = '';

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url) => {
            calledUrl = url;
            return { success: true, data: { content: [] } };
        };

        try {
            await IntegrationCoreApi.listApiKeys({ scope: 'COMPANY', companyId: 42, status: 'ACTIVE', page: 1, size: 20 });
            assert.match(calledUrl, /\/api\/v1\/integrations\/api-keys\?/);
            assert.match(calledUrl, /scope=COMPANY/);
            assert.match(calledUrl, /companyId=42/);
            assert.match(calledUrl, /status=ACTIVE/);
            assert.match(calledUrl, /page=1/);
            assert.match(calledUrl, /size=20/);
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('rotateApiKey issues POST to rotate endpoint', async () => {
        let calledUrl = '';
        let calledOptions = {};

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { rawApiKey: 'hyrr_live_newkey' } };
        };

        try {
            await IntegrationCoreApi.rotateApiKey(99, { reason: 'Quarterly rotation' });
            assert.equal(calledUrl, '/api/v1/integrations/api-keys/99/rotate');
            assert.equal(calledOptions.method, 'POST');
            assert.equal(JSON.parse(calledOptions.body).reason, 'Quarterly rotation');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('revokeApiKey issues POST to revoke endpoint', async () => {
        let calledUrl = '';
        let calledOptions = {};

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { status: 'REVOKED' } };
        };

        try {
            await IntegrationCoreApi.revokeApiKey(99, { reason: 'Decommissioned' });
            assert.equal(calledUrl, '/api/v1/integrations/api-keys/99/revoke');
            assert.equal(calledOptions.method, 'POST');
            assert.equal(JSON.parse(calledOptions.body).reason, 'Decommissioned');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderApiKeyStatusBadge formats all key states accurately', () => {
        assert.match(renderApiKeyStatusBadge('ACTIVE'), /ACTIVE/);
        assert.match(renderApiKeyStatusBadge('EXPIRED'), /EXPIRED/);
        assert.match(renderApiKeyStatusBadge('REVOKED'), /REVOKED/);
    });

    await t.test('renderApiKeyCard renders safe masked metadata without exposing secret hashes', () => {
        const keyDto = {
            id: 5,
            keyIdentifier: 'a1b2c3d4e5f6g7h8',
            name: 'Candidate Sync Service',
            keyPrefix: 'hyrr_live',
            ownershipScope: 'COMPANY',
            environment: 'live',
            rateLimitPerMinute: 120,
            status: 'ACTIVE',
            scopes: ['READ_JOBS', 'READ_APPLICATIONS'],
            createdBy: 'recruiter@company.com'
        };

        const html = renderApiKeyCard(keyDto);
        assert.match(html, /Candidate Sync Service/);
        assert.match(html, /hyrr_live_a1b2c3d4e5f6g7h8_&bull;&bull;&bull;&bull;&bull;&bull;&bull;&bull;/);
        assert.match(html, /READ_JOBS/);
        assert.match(html, /READ_APPLICATIONS/);
        assert.match(html, /120 req\/min/);
        // Never exposes raw key or hash
        assert.doesNotMatch(html, /keyHash/);
        assert.doesNotMatch(html, /rawApiKey/);
    });
});
