// ==================================================
// COMPANY OWNER RECRUITMENT - INTERVIEWS API
// Location: company-owner/recruitment/interviews/interviews.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    /**
     * Get scheduled interviews for company
     */
    async getInterviews(companyId, params = {}) {
        const query = new URLSearchParams();
        if (companyId) query.append('companyId', companyId);
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 50);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/company/${companyId}/interviews${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (error) {
            try {
                return await apiClient.request(`/api/recruiter/interviews${qs ? '?' + qs : ''}`, { method: 'GET' });
            } catch (e2) {
                return { success: true, data: [] };
            }
        }
    },

    /**
     * Get interview stats summary
     */
    async getInterviewStats(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/interviews/stats`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    }
};
