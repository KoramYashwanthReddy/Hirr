import { apiClient } from '/js/core/api-client.js';

export const bountyPoliciesApi = {
    async listPolicies(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    },

    async getPolicy(companyId, campaignId, policyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/${encodeURIComponent(policyId)}`,
            { method: 'GET' }
        );
    },

    async createPolicy(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async updatePolicy(companyId, campaignId, policyId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/${encodeURIComponent(policyId)}`,
            {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async activatePolicy(companyId, campaignId, policyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/${encodeURIComponent(policyId)}/activate`,
            { method: 'POST' }
        );
    },

    async retirePolicy(companyId, campaignId, policyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/${encodeURIComponent(policyId)}/retire`,
            { method: 'POST' }
        );
    },

    async getPolicyVersions(companyId, campaignId, policyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/${encodeURIComponent(policyId)}/versions`,
            { method: 'GET' }
        );
    },

    async previewCalculation(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/preview`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async evaluateReward(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/evaluate`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getCalculations(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/bounty-policies/calculations?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    },

    async getCompanyCreditAwards(companyId) {
        return await apiClient.request(
            `/api/v1/referral-credits-integration/awards/company/${encodeURIComponent(companyId)}`,
            { method: 'GET' }
        );
    },

    async getCreditRewardPolicies(companyId) {
        return await apiClient.request(
            `/api/v1/referral-credits-domain/reward-policies/company/${encodeURIComponent(companyId)}`,
            { method: 'GET' }
        );
    }
};

