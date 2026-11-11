import { apiClient } from '/js/core/api-client.js';

export const taxComplianceApi = {
    // Policies
    async getPolicies(companyId, page = 0, size = 20) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/policies?page=${page}&size=${size}`);
    },

    async getPolicy(companyId, policyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}`);
    },

    async getPolicyVersions(companyId, policyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/versions`);
    },

    async createDraftPolicy(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies`, data);
    },

    async updatePolicy(companyId, policyId, data) {
        return apiClient.put(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}`, data);
    },

    async submitPolicyForReview(companyId, policyId) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/submit-review`);
    },

    async approvePolicy(companyId, policyId) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/approve`);
    },

    async publishPolicy(companyId, policyId) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/publish`);
    },

    async suspendPolicy(companyId, policyId, reason) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/suspend`, { reason });
    },

    async retirePolicy(companyId, policyId, reason) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/policies/${policyId}/retire`, { reason });
    },

    // Recipient Tax Profiles
    async getRecipientProfile(companyId, userId) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/recipient-profiles/${userId}`);
    },

    async updateRecipientProfile(companyId, userId, data) {
        return apiClient.put(`/api/v1/companies/${companyId}/referral-tax/recipient-profiles/${userId}`, data);
    },

    async verifyRecipientDocumentation(companyId, userId, notes) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/recipient-profiles/${userId}/verify-documentation`, { notes });
    },

    // Classifications & Clearance
    async getClassifications(companyId, status = null, page = 0, size = 20) {
        const query = status ? `?status=${status}&page=${page}&size=${size}` : `?page=${page}&size=${size}`;
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/classifications${query}`);
    },

    async getClassificationByReference(companyId, reference) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/classifications/${reference}`);
    },

    async classifyReward(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/classifications`, data);
    },

    async reviewClassification(companyId, reference, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/referral-tax/classifications/${reference}/review`, data);
    },

    async verifyClearance(companyId, rewardObligationReference) {
        return apiClient.get(`/api/v1/companies/${companyId}/referral-tax/classifications/clearance/${rewardObligationReference}`);
    }
};

