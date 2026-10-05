// ==================================================
// COMPANY OWNER PROFILE API
// Location: company-owner/profile/profile.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    /**
     * Get Company Owner profile
     */
    async getProfile() {
        return await apiClient.request('/api/company/owner-profile', { method: 'GET' });
    },

    /**
     * Update Company Owner profile
     */
    async updateProfile(data) {
        return await apiClient.request('/api/company/owner-profile', {
            method: 'PUT',
            body: data
        });
    }
};
