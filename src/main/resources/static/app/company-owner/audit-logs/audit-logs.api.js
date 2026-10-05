// ==================================================
// COMPANY OWNER AUDIT LOGS API
// Location: company-owner/audit-logs/audit-logs.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const auditLogsApi = {
    /**
     * Get organization activity audit logs
     */
    async getActivityLogs(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 50);
        if (params.search) query.append('search', params.search);
        if (params.action) query.append('action', params.action);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/company/${companyId}/activity${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (e) {
            return { success: false, data: [] };
        }
    },

    /**
     * Get audit statistics
     */
    async getAuditStats(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/activity/stats`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    }
};
