// ==================================================
// COMPANY OWNER RECRUITMENT - TALENT POOL API
// Location: company-owner/recruitment/talent-pool/talent-pool.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const talentPoolApi = {
    /**
     * Get archived / sourced talent pool profiles
     */
    async getTalentPool(params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.tag) query.append('tag', params.tag);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/company/talent-pool${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (e) {
            return { success: true, data: [] };
        }
    },

    /**
     * Add candidate to specific talent pool community
     */
    async addToPool(candidateData) {
        try {
            return await apiClient.request('/api/company/talent-pool', {
                method: 'POST',
                body: candidateData
            });
        } catch (e) {
            return { success: false, error: e };
        }
    }
};
