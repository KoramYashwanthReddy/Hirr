import { apiClient } from '/js/core/api-client.js';

export const referralFundingApi = {
    async getFundingAccount(companyId, currency = 'USD') {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/account?currency=${encodeURIComponent(currency)}`, {
            method: 'GET'
        });
    },

    async getFundingBalance(companyId, currency = 'USD') {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/balance?currency=${encodeURIComponent(currency)}`, {
            method: 'GET'
        });
    },

    async initiateFunding(companyId, payload) {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/transactions`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async confirmFunding(companyId, transactionReference, payload) {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/transactions/${encodeURIComponent(transactionReference)}/confirm`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async cancelFunding(companyId, transactionReference, reason) {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/transactions/${encodeURIComponent(transactionReference)}/cancel`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    },

    async getTransactionHistory(companyId, { status, currency, page = 0, size = 10 } = {}) {
        let url = `/api/v1/companies/${companyId}/referral-funding/transactions?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        if (currency) url += `&currency=${encodeURIComponent(currency)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getTransactionDetails(companyId, transactionReference) {
        return await apiClient.request(`/api/v1/companies/${companyId}/referral-funding/transactions/${encodeURIComponent(transactionReference)}`, {
            method: 'GET'
        });
    }
};

