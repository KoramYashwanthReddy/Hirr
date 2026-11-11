import { apiClient } from '/js/core/api-client.js';

export const budgetReconciliationApi = {
    async initiateReconciliation(companyId, payload = {}) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/reconciliation-runs`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getReconciliationRuns(companyId, page = 0, size = 10) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/reconciliation-runs?page=${page}&size=${size}`,
            { method: 'GET' }
        );
    },

    async getReconciliationRun(companyId, runId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/reconciliation-runs/${encodeURIComponent(runId)}`,
            { method: 'GET' }
        );
    },

    async getDiscrepancies(companyId, runId = null, status = null, page = 0, size = 20) {
        let url = `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/discrepancies?page=${page}&size=${size}`;
        if (runId) url += `&runId=${encodeURIComponent(runId)}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async getDiscrepancy(companyId, discrepancyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/discrepancies/${encodeURIComponent(discrepancyId)}`,
            { method: 'GET' }
        );
    },

    async updateDiscrepancyStatus(companyId, discrepancyId, payload) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/discrepancies/${encodeURIComponent(discrepancyId)}/status`,
            {
                method: 'PATCH',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
            }
        );
    },

    async getSummary(companyId) {
        return await apiClient.request(
            `/api/v1/companies/${encodeURIComponent(companyId)}/referral-budget/reconciliation-summary`,
            { method: 'GET' }
        );
    }
};

