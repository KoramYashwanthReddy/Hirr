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
    async getUnreadNotificationCount() {
        try {
            const res = await apiClient.request('/api/notifications/unread-count', { method: 'GET' });
            if (res && res.data && typeof res.data.count === 'number') {
                return res.data.count;
            }
            return 0;
        } catch {
            return 0;
        }
    },
    async getMessagingCount() {
        try {
            const res = await apiClient.request('/api/dashboard/summary', { method: 'GET' });
            if (res && res.data && typeof res.data.upcomingInterviews === 'number') {
                return res.data.upcomingInterviews;
            }
            return 0;
        } catch {
            return 0;
        }
    },
    async getUpcomingInterviewsCount() {
        try {
            const res = await apiClient.request('/api/dashboard/summary', { method: 'GET' });
            if (res && res.data && typeof res.data.upcomingInterviews === 'number') {
                return res.data.upcomingInterviews;
            }
            return 0;
        } catch {
            return 0;
        }
    }
};

