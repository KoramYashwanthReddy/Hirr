import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        return await apiClient.request('/api/users/me', { method: 'GET' });
    },
    async updateProfile(profileData) {
        return await apiClient.request('/api/users/me', {
            method: 'PUT',
            body: profileData
        });
    }
};
