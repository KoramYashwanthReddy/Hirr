// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE API
// Location: company-owner/organization/company-profile/company-profile.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const companyProfileApi = {
    /**
     * Get authorized authenticated user's canonical company profile
     */
    async getMyProfile() {
        return await apiClient.request('/api/company/my-company', { method: 'GET' });
    },

    /**
     * Get company public & organization profile by ID
     */
    async getProfile(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/profile`, { method: 'GET' });
        } catch (e) {
            return null;
        }
    },

    /**
     * Update company organization profile details
     */
    async updateProfile(companyId, profileData) {
        return await apiClient.request(`/api/company/${companyId}/profile`, {
            method: 'PUT',
            body: profileData
        });
    }
};
