import { apiClient } from '/js/core/api-client.js';

export const sidebarApi = {
    async getSidebarCounts() {
        try {
            const summary = await apiClient.request('/api/dashboard/summary', { method: 'GET' });
            return summary.data || { activeApplications: 0, upcomingInterviews: 0, unreadNotifications: 0 };
        } catch (e) {
            return { activeApplications: 0, upcomingInterviews: 0, unreadNotifications: 0 };
        }
    }
};
