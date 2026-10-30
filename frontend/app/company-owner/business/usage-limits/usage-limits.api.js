// ==================================================
// COMPANY OWNER BUSINESS - USAGE & LIMITS API
// Location: company-owner/business/usage-limits/usage-limits.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const usageLimitsApi = {
    /**
     * Get organization quota usage & thresholds from authoritative Workspace Usage API
     */
    async getUsageLimits(companyId) {
        try {
            const url = companyId
                ? `/api/v1/workspace/usage?companyId=${encodeURIComponent(companyId)}`
                : '/api/v1/workspace/usage';
            const res = await apiClient.request(url, { method: 'GET' });
            return res?.data || res;
        } catch (e) {
            console.warn('[UsageLimitsApi] Failed to fetch workspace usage from backend:', e);
            throw e;
        }
    }
};
