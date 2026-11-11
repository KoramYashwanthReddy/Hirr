/**
 * Module 86: Cross-Tenant Financial Funding, Credit Liability & Reconciliation API Client
 * Enterprise Super Admin API Adapter
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.FinancialApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_URL_V1 = '/api/v1/superadmin/referrals/financial';
    const BASE_URL_FALLBACK = '/api/superadmin/referrals/financial';

    function getAuthToken() {
        if (typeof localStorage === 'undefined') return '';
        return localStorage.getItem('hyrr_access_token') ||
            localStorage.getItem('auth_token') ||
            localStorage.getItem('token') ||
            localStorage.getItem('hyrr_token') || '';
    }

    async function request(endpoint, options = {}) {
        const token = getAuthToken();
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
            ...(options.headers || {})
        };

        const config = {
            ...options,
            headers
        };

        let response;
        try {
            response = await fetch(`${BASE_URL_V1}${endpoint}`, config);
            if (response.status === 404) {
                // Fallback route
                response = await fetch(`${BASE_URL_FALLBACK}${endpoint}`, config);
            }
        } catch (err) {
            try {
                response = await fetch(`${BASE_URL_FALLBACK}${endpoint}`, config);
            } catch (fallbackErr) {
                throw new Error(`Network failure communicating with Financial API: ${fallbackErr.message}`);
            }
        }

        if (response.status === 401 || response.status === 403) {
            if (typeof window !== 'undefined' && window.location) {
                console.warn('Unauthorized access to Super Admin Financial API');
            }
        }

        const data = await response.json().catch(() => ({}));
        if (!response.ok) {
            const errorMessage = data.message || `Request failed with status ${response.status}`;
            const error = new Error(errorMessage);
            error.status = response.status;
            error.data = data;
            throw error;
        }

        return data.data !== undefined ? data.data : data;
    }

    return {
        async getOverview(preset = 'LAST_30_DAYS', startDate = null, endDate = null) {
            const params = new URLSearchParams();
            if (preset) params.append('preset', preset);
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);
            return request(`/overview?${params.toString()}`);
        },

        async getExposureBreakdown() {
            return request('/exposure');
        },

        async getTenants(search = '', page = 0, size = 15, startDate = null, endDate = null) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (search && search.trim()) params.append('search', search.trim());
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);
            return request(`/tenants?${params.toString()}`);
        },

        async getTenantDetail(companyId, startDate = null, endDate = null) {
            const params = new URLSearchParams();
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);
            const query = params.toString() ? `?${params.toString()}` : '';
            return request(`/tenants/${companyId}${query}`);
        },

        async getCampaigns(companyId = null, page = 0, size = 15) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (companyId) params.append('companyId', String(companyId));
            return request(`/campaigns?${params.toString()}`);
        },

        async getReconciliationSummary() {
            return request('/reconciliation/summary');
        },

        async getReconciliationRuns(page = 0, size = 10) {
            return request(`/reconciliation/runs?page=${page}&size=${size}`);
        },

        async getReconciliationFindings(category = null, status = null, companyId = null, page = 0, size = 20) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (category) params.append('category', category);
            if (status) params.append('status', status);
            if (companyId) params.append('companyId', String(companyId));
            return request(`/reconciliation/findings?${params.toString()}`);
        },

        async executeReadOnlyReconciliation(body = { scope: 'ALL' }) {
            return request('/reconciliation/execute', {
                method: 'POST',
                body: JSON.stringify(body)
            });
        },

        async getTransactionDrilldown(companyId = null, accountPositionId = null, transactionType = null, page = 0, size = 20) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (companyId) params.append('companyId', String(companyId));
            if (accountPositionId) params.append('accountPositionId', String(accountPositionId));
            if (transactionType) params.append('transactionType', transactionType);
            return request(`/drilldown/transactions?${params.toString()}`);
        }
    };
}));

