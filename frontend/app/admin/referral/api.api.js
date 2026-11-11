/**
 * Referral API Architecture & Standardized Error Handling API Client (Module 04)
 * Connects to /api/v1/referrals/api endpoints for endpoint registry, error code catalogue,
 * diagnostic error simulations, and payload validation sweeps.
 */

import { referralClient } from './referral-client.js';

export const referralApiDocs = {
    async getOverview() {
        return referralClient.get('/api/v1/referrals/api/overview');
    },

    async getEndpoints() {
        return referralClient.get('/api/v1/referrals/api/endpoints');
    },

    async getErrors() {
        return referralClient.get('/api/v1/referrals/api/errors');
    },

    async validatePayload(payload) {
        return referralClient.post('/api/v1/referrals/api/validate-payload', payload);
    },

    async simulateError(simulationRequest) {
        return referralClient.post('/api/v1/referrals/api/simulate-error', simulationRequest);
    }
};

if (typeof window !== 'undefined') {
    window.referralApiDocs = referralApiDocs;
}

