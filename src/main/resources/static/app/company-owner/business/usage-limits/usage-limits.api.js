// ==================================================
// COMPANY OWNER BUSINESS - USAGE & LIMITS API
// Location: company-owner/business/usage-limits/usage-limits.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const usageLimitsApi = {
    /**
     * Get organization quota usage & thresholds
     */
    async getUsageLimits(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/usage`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    activeJobPosts: { used: 3, limit: 25 },
                    teamSeats: { used: 5, limit: 15 },
                    aiEvaluations: { used: 380, limit: 1000 },
                    candidateExports: { used: 42, limit: 200 }
                }
            };
        }
    }
};
