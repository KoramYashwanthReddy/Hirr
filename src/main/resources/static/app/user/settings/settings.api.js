import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    async getPreferences() {
        try {
            return await apiClient.request('/api/preferences', { method: 'GET' });
        } catch (err) {
            console.warn('Failed to load user preferences from backend, using fallback state:', err);
            return null;
        }
    },

    async updatePreferences(data) {
        return await apiClient.request('/api/preferences', {
            method: 'PATCH',
            body: data
        });
    },

    async changePassword(passwordData) {
        return await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: passwordData
        });
    },

    async hibernateAccount(hibernateData) {
        return await apiClient.request('/api/preferences', {
            method: 'PATCH',
            body: {
                hibernated: true,
                hibernateReason: hibernateData.reason || 'Other',
                hibernateFeedback: hibernateData.feedback || ''
            }
        });
    },

    async closeAccount(reason) {
        return await apiClient.request('/api/preferences', {
            method: 'PATCH',
            body: {
                hibernated: true,
                hibernateReason: 'ACCOUNT_CLOSED: ' + (reason || '')
            }
        });
    }
};
