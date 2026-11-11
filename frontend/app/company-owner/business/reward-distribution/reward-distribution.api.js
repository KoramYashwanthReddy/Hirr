import { apiClient } from '/js/core/api-client.js';

export const rewardDistributionApi = {
    async listPolicies(companyId = null, campaignId = null, page = 0, size = 15) {
        let url = `/api/v1/referral/commission-policies?page=${page}&size=${size}`;
        if (companyId) url += `&companyId=${encodeURIComponent(companyId)}`;
        if (campaignId) url += `&campaignId=${encodeURIComponent(campaignId)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getPolicy(policyId) {
        return await apiClient.request(`/api/v1/referral/commission-policies/${encodeURIComponent(policyId)}`, { method: 'GET' });
    },

    async createPolicy(payload) {
        return await apiClient.request('/api/v1/referral/commission-policies', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
    },

    async updatePolicy(policyId, payload) {
        return await apiClient.request(`/api/v1/referral/commission-policies/${encodeURIComponent(policyId)}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
    },

    async activatePolicy(policyId) {
        return await apiClient.request(`/api/v1/referral/commission-policies/${encodeURIComponent(policyId)}/activate`, {
            method: 'POST'
        });
    },

    async retirePolicy(policyId) {
        return await apiClient.request(`/api/v1/referral/commission-policies/${encodeURIComponent(policyId)}/retire`, {
            method: 'POST'
        });
    },

    async getPolicyVersions(policyId) {
        return await apiClient.request(`/api/v1/referral/commission-policies/${encodeURIComponent(policyId)}/versions`, {
            method: 'GET'
        });
    },

    async previewDistribution(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/referral/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reward-distributions/preview`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async calculateDistribution(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/referral/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reward-distributions/calculate`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getDistributions(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/referral/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reward-distributions?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    }
};

