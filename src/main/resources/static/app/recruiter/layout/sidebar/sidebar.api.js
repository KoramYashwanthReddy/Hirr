import { apiClient } from '/js/core/api-client.js';

export const sidebarApi = {
    async getSidebarStats() {
        try {
            const res = await apiClient.request('/api/recruiter/sidebar-stats');
            return res?.data || res;
        } catch (e) {
            return {
                openJobs: 0,
                pendingApps: 0,
                interviewsToday: 0,
                pendingOffers: 0,
                overdueTasks: 0,
                pendingFeedback: 0
            };
        }
    }
};
