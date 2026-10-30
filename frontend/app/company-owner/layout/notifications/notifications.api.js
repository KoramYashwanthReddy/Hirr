// ==================================================
// COMPANY OWNER NOTIFICATIONS API
// Location: company-owner/layout/notifications/notifications.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    /**
     * Fetch paginated notifications list for the authenticated user
     */
    async getNotifications(params = {}) {
        const query = new URLSearchParams();
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        if (params.sortDirection) query.append('sortDirection', params.sortDirection);
        const qs = query.toString();
        return await apiClient.request(`/api/notifications${qs ? '?' + qs : ''}`, { method: 'GET' });
    },

    /**
     * Fetch unread notifications list
     */
    async getUnreadNotifications(params = {}) {
        const query = new URLSearchParams();
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const qs = query.toString();
        return await apiClient.request(`/api/notifications/unread${qs ? '?' + qs : ''}`, { method: 'GET' });
    },

    /**
     * Get unread notification count
     */
    async getUnreadCount() {
        return await apiClient.request('/api/notifications/unread-count', { method: 'GET' });
    },

    /**
     * Mark a specific notification as read
     */
    async markAsRead(notificationId) {
        return await apiClient.request(`/api/notifications/${notificationId}/read`, { method: 'PATCH' });
    },

    /**
     * Mark all notifications as read
     */
    async markAllAsRead() {
        return await apiClient.request('/api/notifications/read-all', { method: 'PATCH' });
    },

    /**
     * Fetch notification preferences
     */
    async getPreferences() {
        return await apiClient.request('/api/notifications/preferences', { method: 'GET' });
    },

    /**
     * Update notification preferences
     */
    async updatePreferences(preferences) {
        return await apiClient.request('/api/notifications/preferences', {
            method: 'PUT',
            body: JSON.stringify(preferences)
        });
    }
};
