/**
 * HirrApp Platform Administration & Governance Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 */

import { httpClient } from '../http-client.js';

export const adminAdapter = {
    async getDashboardMetrics() {
        return await httpClient.get('/api/super-admin/dashboard');
    },

    async getVerifications(page = 0, size = 20, search = '', status = '', riskLevel = '') {
        return await httpClient.get('/api/super-admin/verifications', {
            params: { page, size, search, status, riskLevel }
        });
    },

    async getVerificationDetails(companyId) {
        return await httpClient.get(`/api/super-admin/verifications/${companyId}`);
    },

    async processVerificationAction(companyId, action, reason = '', requestedInformationItems = [], internalNotes = '') {
        return await httpClient.post(`/api/super-admin/verifications/${companyId}/action`, {
            action,
            reason,
            requestedInformationItems,
            internalNotes
        }, {
            idempotent: false,
            retries: 0
        });
    },

    async getSystemHealth() {
        return await httpClient.get('/api/super-admin/system-health/overview', {
            timeoutCategory: 'health'
        });
    },

    async getAuditLogs(page = 0, size = 20, category = '') {
        const params = { page, size };
        if (category) params.category = category;
        return await httpClient.get('/api/v1/superadmin/audit', { params });
    }
};
