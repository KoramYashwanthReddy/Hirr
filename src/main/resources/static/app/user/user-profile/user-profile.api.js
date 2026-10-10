import { apiClient } from '/js/core/api-client.js';

export const userProfileApi = {
    async getUserProfile(userId) {
        if (userId) {
            return await apiClient.request(`/api/profile/user/${userId}`);
        } else {
            return await apiClient.request('/api/profile');
        }
    },

    async connectWithUser(userId) {
        return await apiClient.request(`/api/network/connect/${userId}`, {
            method: 'POST'
        });
    },

    async endorseSkill(userId, skillId) {
        return await apiClient.request(`/api/network/endorse`, {
            method: 'POST',
            body: { userId, skillId }
        });
    }
};
