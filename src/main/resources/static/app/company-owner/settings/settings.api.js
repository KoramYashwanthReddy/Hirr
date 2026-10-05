// ==================================================
// COMPANY OWNER SETTINGS API
// Location: company-owner/settings/settings.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    /**
     * Get organization workspace settings
     */
    async getSettings(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/settings`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: {
                    workspaceName: 'HirrApp Technologies',
                    timezone: 'Asia/Kolkata (IST)',
                    defaultCurrency: 'USD ($)',
                    emailNotifications: true,
                    autoArchiveDays: 90
                }
            };
        }
    },

    /**
     * Save updated settings
     */
    async updateSettings(companyId, settingsData) {
        return await apiClient.request(`/api/company/${companyId}/settings`, {
            method: 'PUT',
            body: settingsData
        });
    }
};
