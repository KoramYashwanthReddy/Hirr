/**
 * HirrApp — Module 55 Financial Reconciliation, Exception Queue & Operational Reporting Engine
 * Super Admin API Client
 */

(function (window) {
    'use strict';

    function getAuthToken() {
        return localStorage.getItem('hyrrapp_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token');
    }

    async function request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const token = getAuthToken();
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        const response = await fetch(url, config);

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Unauthorized');
        }

        if (response.status === 204) {
            return null;
        }

        // CSV or file blob download
        const contentType = response.headers.get('content-type');
        if (contentType && contentType.includes('text/csv')) {
            return await response.blob();
        }

        const data = await response.json();

        if (!response.ok) {
            const errMessage = data.message || data.error || `HTTP error ${response.status}`;
            const err = new Error(errMessage);
            err.status = response.status;
            err.data = data;
            throw err;
        }

        return data;
    }

    const ReconciliationApi = {
        // Operational Overview & Metrics
        getOverview: () => request('/api/super-admin/billing/reconciliation/overview'),
        getAgingReport: () => request('/api/super-admin/billing/reconciliation/reports/aging'),

        // Reconciliation Runs
        getRuns: (params = {}) => {
            const query = new URLSearchParams(params).toString();
            return request(`/api/super-admin/billing/reconciliation/runs${query ? '?' + query : ''}`);
        },

        getRunDetails: (runId) => request(`/api/super-admin/billing/reconciliation/runs/${runId}`),

        triggerRun: (payload) => request('/api/super-admin/billing/reconciliation/runs', {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        retryRun: (runId) => request(`/api/super-admin/billing/reconciliation/runs/${runId}/retry`, {
            method: 'POST'
        }),

        cancelRun: (runId, reason) => request(`/api/super-admin/billing/reconciliation/runs/${runId}/cancel`, {
            method: 'POST',
            body: JSON.stringify({ reason: reason || 'Cancelled by Super Administrator' })
        }),

        // Financial Discrepancies & Exceptions
        getDiscrepancies: (params = {}) => {
            const query = new URLSearchParams(params).toString();
            return request(`/api/super-admin/billing/reconciliation/discrepancies${query ? '?' + query : ''}`);
        },

        getDiscrepancy: (id) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}`),

        triageDiscrepancy: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/triage`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        assignDiscrepancy: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/assign`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        addNote: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/notes`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        suppressDiscrepancy: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/suppress`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        unsuppressDiscrepancy: (id) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/unsuppress`, {
            method: 'POST'
        }),

        // Safe Remediation & Approval
        previewRemediation: (id) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/remediation/preview`),

        approveRemediation: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/remediation/approve`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        executeRemediation: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/remediation/execute`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        resolveDiscrepancy: (id, payload) => request(`/api/super-admin/billing/reconciliation/discrepancies/${id}/resolve`, {
            method: 'POST',
            body: JSON.stringify(payload)
        }),

        // Export
        exportCsv: (params = {}) => {
            const query = new URLSearchParams(params).toString();
            return request(`/api/super-admin/billing/reconciliation/export/csv${query ? '?' + query : ''}`);
        }
    };

    window.ReconciliationApi = ReconciliationApi;

})(window);
