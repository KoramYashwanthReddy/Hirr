import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    async getNotifications(page = 0, size = 20, sortDirection = 'desc', status = null, category = null) {
        let url = `/api/notifications?page=${page}&size=${size}&sortDirection=${sortDirection}`;
        if (status && status !== 'all') {
            url += `&status=${encodeURIComponent(status)}`;
        }
        if (category && category !== 'all') {
            url += `&category=${encodeURIComponent(category)}`;
        }
        return await apiClient.request(url);
    },

    async getUnreadNotifications(page = 0, size = 20, category = null) {
        let url = `/api/notifications/unread?page=${page}&size=${size}`;
        if (category && category !== 'all') {
            url += `&category=${encodeURIComponent(category)}`;
        }
        return await apiClient.request(url);
    },

    async getUnreadCount() {
        return await apiClient.request('/api/notifications/unread-count');
    },

    async markAsRead(id) {
        return await apiClient.request(`/api/notifications/${id}/read`, {
            method: 'PATCH'
        });
    },

    async markAsUnread(id) {
        return await apiClient.request(`/api/notifications/${id}/unread`, {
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
    },

    async triggerDigest(frequency = 'DAILY') {
        return await apiClient.request(`/api/notifications/digests/trigger?frequency=${encodeURIComponent(frequency)}`, {
            method: 'POST'
        });
    },

    async getDigests(page = 0, size = 10) {
        return await apiClient.request(`/api/notifications/digests?page=${page}&size=${size}`);
    },

    // Module 25: Real-time SSE and Browser Push
    async getStreamTicket() {
        return await apiClient.request('/api/notifications/stream-ticket', {
            method: 'POST'
        });
    },

    async getVapidPublicKey() {
        return await apiClient.request('/api/notifications/push/vapid-public-key');
    },

    async subscribePush(subscriptionData) {
        return await apiClient.request('/api/notifications/push/subscribe', {
            method: 'POST',
            body: subscriptionData
        });
    },

    async unsubscribePush(endpoint) {
        return await apiClient.request(`/api/notifications/push/unsubscribe?endpoint=${encodeURIComponent(endpoint)}`, {
            method: 'DELETE'
        });
    }
};
