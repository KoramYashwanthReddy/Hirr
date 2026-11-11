import { apiClient } from '/js/core/api-client.js';

export const ledgerApi = {
    async getJournals(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.sourceModule) query.append('sourceModule', params.sourceModule);
        if (params.fromDate) query.append('fromDate', params.fromDate);
        if (params.toDate) query.append('toDate', params.toDate);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        return apiClient.get(`/api/v1/companies/${companyId}/ledger/journals?${query.toString()}`);
    },

    async getJournal(companyId, journalId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/journals/${journalId}`);
    },

    async getJournalByReference(companyId, journalNumber) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/journals/by-reference/${journalNumber}`);
    },

    async compensateJournal(companyId, journalId, reason) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/journals/${journalId}/compensate`, { reason });
    },

    async getAccountBalances(companyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/balances`);
    },

    async getAccountBalance(companyId, accountCode, currency = 'USD') {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/balances/${accountCode}?currency=${currency}`);
    },

    // ── Module 47: Accounts & Hierarchy ──
    async getAccounts(companyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/accounts`);
    },

    async getAccountTree(companyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/accounts/tree`);
    },

    async createAccount(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/accounts`, data);
    },

    async updateAccount(companyId, accountId, data) {
        return apiClient.put(`/api/v1/companies/${companyId}/ledger/accounts/${accountId}`, data);
    },

    async deleteAccount(companyId, accountId) {
        return apiClient.delete(`/api/v1/companies/${companyId}/ledger/accounts/${accountId}`);
    },

    // ── Module 47: Classifications & Mappings ──
    async getClassifications(companyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/classifications`);
    },

    async getMappings(companyId) {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/mappings`);
    },

    async createMapping(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/mappings`, data);
    },

    async retireMapping(companyId, mappingId) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/mappings/${mappingId}/retire`);
    },

    async resolveMapping(companyId, classificationCode, currency = 'USD') {
        return apiClient.get(`/api/v1/companies/${companyId}/ledger/mappings/resolve?classificationCode=${classificationCode}&currency=${currency}`);
    },

    // ── Module 48: Atomic Posting & Invariants ──
    async validateJournal(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/journals/validate`, data);
    },

    async postClassifiedTransaction(companyId, data) {
        return apiClient.post(`/api/v1/companies/${companyId}/ledger/journals/classified`, data);
    }
};

