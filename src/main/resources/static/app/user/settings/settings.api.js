import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    async changePassword(passwordData) {
        return await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: passwordData
        });
    },
    async getPreferences() {
        return await apiClient.request('/api/preferences', { method: 'GET' });
    }
};
