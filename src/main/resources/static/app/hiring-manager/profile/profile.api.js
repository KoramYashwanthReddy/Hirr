import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        const res = await apiClient.request('/api/hiring-manager/profile', { method: 'GET' });
        return res && res.data ? res.data : res;
    },

    async updateProfile(profileData) {
        return await apiClient.request('/api/hiring-manager/profile', {
            method: 'PUT',
            body: profileData
        });
    }
};
