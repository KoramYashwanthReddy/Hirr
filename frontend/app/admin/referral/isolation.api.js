/**
 * Multi-Tenant Referral Isolation & Database Security Enforcement API Client (Module 06)
 * Connects to /api/v1/referrals/tenant-isolation endpoints for table ownership matrix,
 * PostgreSQL RLS & composite FK inspection, tenant context verification, and cross-tenant simulation.
 */

import { referralClient } from './referral-client.js';

export const referralIsolationApi = {
    async getOverview() {
        return referralClient.get('/api/v1/referrals/tenant-isolation/overview');
    },

    async getOwnershipMatrix() {
        return referralClient.get('/api/v1/referrals/tenant-isolation/ownership-matrix');
    },

    async getDatabaseSecurityStatus() {
        return referralClient.get('/api/v1/referrals/tenant-isolation/database-security');
    },

    async verifyContext(verificationRequest) {
        const companyId = verificationRequest && (verificationRequest.requestedCompanyId || verificationRequest.targetCompanyId);
        return referralClient.post('/api/v1/referrals/tenant-isolation/verify-context', {
            requestedCompanyId: companyId,
            requestSource: (verificationRequest && verificationRequest.requestSource) || 'HEADER_X_COMPANY_ID'
        }, {
            companyId: companyId || undefined
        });
    },

    async simulateBoundary(simulationRequest) {
        const actorCompanyId = simulationRequest && (simulationRequest.actorCompanyId || simulationRequest.activeCompanyId);
        const targetCompanyId = simulationRequest && (simulationRequest.targetCompanyId || simulationRequest.targetResourceCompanyId);
        return referralClient.post('/api/v1/referrals/tenant-isolation/simulate-boundary', {
            scenarioType: simulationRequest && simulationRequest.scenarioType,
            actorCompanyId,
            targetCompanyId,
            targetResourceId: (simulationRequest && (simulationRequest.targetResourceId || simulationRequest.resourceId)) || 9001
        }, {
            companyId: actorCompanyId || undefined
        });
    }
};

if (typeof window !== 'undefined') {
    window.referralIsolationApi = referralIsolationApi;
}
