import { apiClient } from '/js/core/api-client.js';

export const topbarApi = {
    async getUserDetails() {
        try {
            const res = await apiClient.request('/api/users/me', { method: 'GET' });
            return res.data || null;
        } catch {
            return null;
        }
    },
    async getNotificationCount() {
        try {
            const res = await apiClient.request('/api/notifications', { method: 'GET' });
            return res.data ? (res.data.totalElements || 0) : 0;
        } catch {
            return 0;
        }
    }
};
