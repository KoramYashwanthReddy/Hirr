import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    async getNotifications(page = 0, size = 20, sortDirection = 'desc') {
        return await apiClient.request(`/api/notifications?page=${page}&size=${size}&sortDirection=${sortDirection}`);
    },

    async getUnreadNotifications(page = 0, size = 20) {
        return await apiClient.request(`/api/notifications/unread?page=${page}&size=${size}`);
    },

    async getUnreadCount() {
        return await apiClient.request('/api/notifications/unread-count');
    },

    async markAsRead(id) {
        return await apiClient.request(`/api/notifications/${id}/read`, {
            method: 'PATCH'
        });
    },

    async markAllAsRead() {
        return await apiClient.request('/api/notifications/read-all', {
            method: 'PATCH'
        });
    },

    async deleteNotification(id) {
        return await apiClient.request(`/api/notifications/${id}`, {
            method: 'DELETE'
        });
    },

    async getPreferences() {
        return await apiClient.request('/api/notifications/preferences');
    },

    async updatePreferences(data) {
        return await apiClient.request('/api/notifications/preferences', {
            method: 'PUT',
            body: data
        });
    }
};
