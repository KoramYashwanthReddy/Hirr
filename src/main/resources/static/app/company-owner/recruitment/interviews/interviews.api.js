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
        const validCompanyId = (companyId && companyId !== 'null' && companyId !== 'undefined') ? companyId : null;
        if (validCompanyId) query.append('companyId', validCompanyId);
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 50);
        const qs = query.toString();

        const endpoint = validCompanyId 
            ? `/api/company/${validCompanyId}/interviews` 
            : `/api/company/interviews`;

        try {
            return await apiClient.request(`${endpoint}${qs ? '?' + qs : ''}`, { method: 'GET' });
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
        const validCompanyId = (companyId && companyId !== 'null' && companyId !== 'undefined') ? companyId : null;
        const endpoint = validCompanyId 
            ? `/api/company/${validCompanyId}/interviews/stats` 
            : `/api/company/interviews/stats`;
        try {
            return await apiClient.request(endpoint, { method: 'GET' });
        } catch (e) {
            return null;
        }
    }
};
