/**
 * Referral Role-Based Access Control & Permission Matrix API Client (Module 05)
 * Connects to /api/v1/referrals/permissions endpoints for permission definitions,
 * role-permission matrix, effective permissions resolution, and live access evaluation.
 */

import { referralClient } from './referral-client.js';

export const referralPermissionsApi = {
    async getOverview() {
        return referralClient.get('/api/v1/referrals/permissions/overview');
    },

    async getDefinitions() {
        return referralClient.get('/api/v1/referrals/permissions/definitions');
    },

    async getMatrix() {
        return referralClient.get('/api/v1/referrals/permissions/matrix');
    },

    async getEffectivePermissions(companyId = null) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return referralClient.get(`/api/v1/referrals/permissions/effective${query}`, {
            companyId: companyId || undefined
        });
    },

    async evaluateAccess(evaluationRequest) {
        return referralClient.post('/api/v1/referrals/permissions/evaluate', evaluationRequest, {
            companyId: evaluationRequest && evaluationRequest.companyId ? evaluationRequest.companyId : undefined
        });
    }
};

if (typeof window !== 'undefined') {
    window.referralPermissionsApi = referralPermissionsApi;
}

