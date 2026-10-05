import { apiClient } from '/js/core/api-client.js';

export const interviewsApi = {
    async getUpcomingInterviews() {
        return await apiClient.request('/api/dashboard/interviews/upcoming', { method: 'GET' });
    },
    async getCalendarSyncStatus(interviewId) {
        return await apiClient.request(`/api/interviews/${interviewId}/calendar`, { method: 'GET' });
    },
    async syncCalendar(interviewId) {
        return await apiClient.request(`/api/interviews/${interviewId}/calendar/sync`, { method: 'POST' });
    }
};
