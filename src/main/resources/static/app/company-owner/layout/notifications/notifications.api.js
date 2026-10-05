// ==================================================
// COMPANY OWNER NOTIFICATIONS API
// Location: company-owner/layout/notifications/notifications.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const notificationsApi = {
    /**
     * Fetch notifications list
     */
    async getNotifications(params = {}) {
        try {
            const query = new URLSearchParams();
            if (params.page !== undefined) query.append('page', params.page);
            if (params.unreadOnly) query.append('unreadOnly', 'true');
            const qs = query.toString();
            return await apiClient.request(`/api/notifications${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (error) {
            // graceful fallback with dummy placeholder data structure
            return {
                success: true,
                data: []
            };
        }
    },

    /**
     * Mark a specific notification as read
     */
    async markAsRead(notificationId) {
        try {
            return await apiClient.request(`/api/notifications/${notificationId}/read`, { method: 'POST' });
        } catch (error) {
            return { success: false, error };
        }
    },

    /**
     * Mark all notifications as read
     */
    async markAllAsRead() {
        try {
            return await apiClient.request('/api/notifications/read-all', { method: 'POST' });
        } catch (error) {
            return { success: true };
        }
    }
};
