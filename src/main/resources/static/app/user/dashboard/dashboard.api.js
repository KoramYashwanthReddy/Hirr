import { apiClient } from '/js/core/api-client.js';

export const dashboardApi = {
    async getOverview() {
        return await apiClient.request('/api/dashboard', { method: 'GET' });
    },
    async getSummary() {
        return await apiClient.request('/api/dashboard/summary', { method: 'GET' });
    },
    async getUpcomingInterviews(limit = 5) {
        return await apiClient.request(`/api/dashboard/interviews/upcoming?limit=${limit}`, { method: 'GET' });
    },
    async getRecentActivity(limit = 10) {
        return await apiClient.request(`/api/dashboard/recent-activity?limit=${limit}`, { method: 'GET' });
    },
    async getMyApplications(page = 0, size = 5) {
        return await apiClient.request(`/api/applications?page=${page}&size=${size}`, { method: 'GET' });
    },
    async getTopCompanies() {
        return await apiClient.request('/api/jobs/top-companies', { method: 'GET' });
    }
};
