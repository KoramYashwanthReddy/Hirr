import test from 'node:test';
import assert from 'node:assert/strict';

import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import {
    renderConsentStatusBadge,
    renderConsentCard,
    renderConsentHistoryTable
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Integration Consent and Authorization Management Frontend Tests (Module 13)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 13 consent endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.createConsentRequest, 'function');
        assert.equal(typeof IntegrationCoreApi.listConsentRequests, 'function');
        assert.equal(typeof IntegrationCoreApi.getConsentRequest, 'function');
        assert.equal(typeof IntegrationCoreApi.approveConsent, 'function');
        assert.equal(typeof IntegrationCoreApi.rejectConsent, 'function');
        assert.equal(typeof IntegrationCoreApi.revokeConsent, 'function');
        assert.equal(typeof IntegrationCoreApi.renewConsent, 'function');
        assert.equal(typeof IntegrationCoreApi.getConsentHistory, 'function');
        assert.equal(typeof IntegrationCoreApi.getInstanceConsentStatus, 'function');
    });

    await t.test('createConsentRequest posts to /api/v1/integrations/consents/requests', async () => {
        let calledUrl = '';
        let calledOptions = {};
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return {
                success: true,
                data: { id: 10, status: 'PENDING', requestedScopes: ['repo'] }
            };
        };

        try {
            const payload = {
                integrationInstanceId: 100,
                requestedScopes: ['repo', 'read:user'],
                purposeExplanation: 'Code review',
                validityDays: 30
            };
            const result = await IntegrationCoreApi.createConsentRequest(payload);
            assert.equal(calledUrl, '/api/v1/integrations/consents/requests');
            assert.equal(calledOptions.method, 'POST');
            assert.deepEqual(JSON.parse(calledOptions.body), payload);
            assert.equal(result.data.status, 'PENDING');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('listConsentRequests appends query params correctly', async () => {
        let calledUrl = '';
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url) => {
            calledUrl = url;
            return { success: true, data: [] };
        };

        try {
            await IntegrationCoreApi.listConsentRequests({ companyId: 42, status: 'PENDING' });
            assert.equal(calledUrl, '/api/v1/integrations/consents/requests?companyId=42&status=PENDING');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('approveConsent posts to /api/v1/integrations/consents/requests/{id}/approve', async () => {
        let calledUrl = '';
        let calledOptions = {};
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { id: 5, status: 'APPROVED' } };
        };

        try {
            const result = await IntegrationCoreApi.approveConsent(5, { approvedScopes: ['repo'] });
            assert.equal(calledUrl, '/api/v1/integrations/consents/requests/5/approve');
            assert.equal(calledOptions.method, 'POST');
            assert.deepEqual(JSON.parse(calledOptions.body), { approvedScopes: ['repo'] });
            assert.equal(result.data.status, 'APPROVED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('rejectConsent posts to /api/v1/integrations/consents/requests/{id}/reject', async () => {
        let calledUrl = '';
        let calledOptions = {};
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { id: 5, status: 'REJECTED' } };
        };

        try {
            const result = await IntegrationCoreApi.rejectConsent(5, { reason: 'Unauthorized access' });
            assert.equal(calledUrl, '/api/v1/integrations/consents/requests/5/reject');
            assert.equal(calledOptions.method, 'POST');
            assert.deepEqual(JSON.parse(calledOptions.body), { reason: 'Unauthorized access' });
            assert.equal(result.data.status, 'REJECTED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('revokeConsent posts to /api/v1/integrations/consents/requests/{id}/revoke', async () => {
        let calledUrl = '';
        let calledOptions = {};
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return { success: true, data: { id: 5, status: 'REVOKED' } };
        };

        try {
            const result = await IntegrationCoreApi.revokeConsent(5, { reason: 'Decommissioned', revokeRemoteProviderAuth: true });
            assert.equal(calledUrl, '/api/v1/integrations/consents/requests/5/revoke');
            assert.equal(calledOptions.method, 'POST');
            assert.deepEqual(JSON.parse(calledOptions.body), { reason: 'Decommissioned', revokeRemoteProviderAuth: true });
            assert.equal(result.data.status, 'REVOKED');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderConsentStatusBadge renders accurate badge HTML per status', () => {
        const approvedBadge = renderConsentStatusBadge('APPROVED');
        assert.match(approvedBadge, /APPROVED/);

        const pendingBadge = renderConsentStatusBadge('PENDING');
        assert.match(pendingBadge, /PENDING/);

        const revokedBadge = renderConsentStatusBadge('REVOKED');
        assert.match(revokedBadge, /REVOKED/);

        const expiredBadge = renderConsentStatusBadge('EXPIRED');
        assert.match(expiredBadge, /EXPIRED/);
    });

    await t.test('renderConsentCard renders card with metadata and actions', () => {
        const mockConsent = {
            id: 12,
            consentKey: 'csnt-github-12',
            instanceId: 100,
            instanceName: 'Enterprise GitHub Instance',
            providerId: 'github',
            scope: 'COMPANY',
            status: 'PENDING',
            canManage: true,
            requestedScopes: ['repo', 'read:user'],
            grantedScopes: [],
            accessPurpose: 'Import test repos',
            expiresAt: '2026-11-12T12:00:00'
        };

        const html = renderConsentCard(mockConsent);
        assert.match(html, /Enterprise GitHub Instance/);
        assert.match(html, /github/);
        assert.match(html, /COMPANY/);
        assert.match(html, /Import test repos/);
        assert.match(html, /btn-approve-consent/);
        assert.match(html, /btn-reject-consent/);
    });

    await t.test('renderConsentHistoryTable renders decision history rows', () => {
        const mockHistory = [
            {
                id: 1,
                action: 'APPROVE',
                previousStatus: 'PENDING',
                newStatus: 'APPROVED',
                actorEmail: 'alice@admin.com',
                details: 'Approved for Q4 project',
                timestamp: '2026-10-12T10:00:00'
            },
            {
                id: 2,
                action: 'REVOKE',
                previousStatus: 'APPROVED',
                newStatus: 'REVOKED',
                actorEmail: 'bob@secops.com',
                details: 'Credential rotated',
                timestamp: '2026-10-12T15:00:00'
            }
        ];

        const html = renderConsentHistoryTable(mockHistory);
        assert.match(html, /alice@admin\.com/);
        assert.match(html, /APPROVE/);
        assert.match(html, /bob@secops\.com/);
        assert.match(html, /REVOKE/);
        assert.match(html, /Credential rotated/);
    });
});
