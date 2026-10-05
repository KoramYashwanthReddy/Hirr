// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE API
// Location: company-owner/organization/company-profile/company-profile.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const companyProfileApi = {
    /**
     * Get company public & organization profile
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
