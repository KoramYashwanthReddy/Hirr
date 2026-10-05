import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    async getNotifications(page = 0, size = 15) {
        return await apiClient.request(`/api/notifications?page=${page}&size=${size}`, { method: 'GET' });
    }
};
