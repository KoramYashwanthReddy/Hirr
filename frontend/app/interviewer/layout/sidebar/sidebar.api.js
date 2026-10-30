import { apiClient } from '/js/core/api-client.js';

export const sidebarApi = {
    async getSidebarSummary() {
        try {
            return await apiClient.request('/api/interviewer/sidebar-summary', { method: 'GET' });
        } catch (err) {
            // Demo fallback if backend endpoint isn't implemented
            return {
                success: true,
                data: {
                    todayInterviews: 4,
                    pendingEvaluations: 3,
                    unreadNotifications: 5
                }
            };
        }
    }
};
