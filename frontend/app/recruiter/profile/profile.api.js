import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getProfile() {
        try {
            const res = await apiClient.request('/api/recruiter/profile');
            return res && res.data ? res.data : res;
        } catch (e) {
            console.warn('Failed to fetch recruiter profile from API:', e);
            return null;
        }
    },

    async updateProfile(data) {
        return await apiClient.request('/api/recruiter/profile', {
            method: 'PUT',
            body: data
        });
    }
};
