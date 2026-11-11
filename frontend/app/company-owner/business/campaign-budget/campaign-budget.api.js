import { apiClient } from '/js/core/api-client.js';

export const campaignBudgetApi = {
    async getCampaignBudget(companyId, campaignId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/budget`,
            { method: 'GET' }
        );
    },

    async allocateBudget(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/budget/allocations`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async modifyBudget(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/budget`,
            {
                method: 'PATCH',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getAllocations(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/budget/allocations?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    },

    async createReservation(companyId, campaignId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reservations`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async releaseReservation(companyId, campaignId, reservationReference, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reservations/${encodeURIComponent(reservationReference)}/release`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async consumeReservation(companyId, campaignId, reservationReference, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reservations/${encodeURIComponent(reservationReference)}/consume`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getReservations(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/reservations?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    },

    async getAuditLogs(companyId, campaignId, page = 0, size = 15) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-campaigns/${encodeURIComponent(campaignId)}/budget/audit-logs?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    }
};

