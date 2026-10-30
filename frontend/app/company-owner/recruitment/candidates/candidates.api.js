// ==================================================
// COMPANY OWNER RECRUITMENT - CANDIDATES API
// Location: company-owner/recruitment/candidates/candidates.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const candidatesApi = {
    /**
     * Get candidate directory with filters
     */
    async getCandidates(params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.skill) query.append('skill', params.skill);
        if (params.location) query.append('location', params.location);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size || 20);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/candidates${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (error) {
            return { success: false, data: [] };
        }
    },

    /**
     * Get candidate details by ID
     */
    async getCandidateById(candidateId) {
        try {
            return await apiClient.request(`/api/candidates/${candidateId}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    }
};
