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
    },
    async getProfileHealth() {
        return await apiClient.request('/api/v1/profile/analytics/health', { method: 'GET' });
    },
    async getProfileCompleteness() {
        return await apiClient.request('/api/v1/profile/analytics/completeness', { method: 'GET' });
    },
    async getProfileViews() {
        return await apiClient.request('/api/v1/profile/analytics/views', { method: 'GET' });
    },
    async getOptimizationRecommendations() {
        return await apiClient.request('/api/v1/profile/analytics/optimization', { method: 'GET' });
    },
    async getWorkspaceUsage() {
        return await apiClient.request('/api/v1/workspace/usage', { method: 'GET' });
    }
};
