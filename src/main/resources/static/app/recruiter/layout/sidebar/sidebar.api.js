import { apiClient } from '/js/core/api-client.js';

export const sidebarApi = {
    async getSidebarStats() {
        try {
            return await apiClient.request('/api/recruiter/sidebar-stats');
        } catch (e) {
            return {
                openJobs: 24,
                pendingApps: 48,
                interviewsToday: 4,
                pendingOffers: 5,
                overdueTasks: 3
            };
        }
    }
};
