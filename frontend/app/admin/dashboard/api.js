import { apiClient } from '/js/core/api-client.js';

export const adminDashboardApi = {
    async getDashboardOverview(range = '6m') {
        return await apiClient.request(`/api/app/admin/dashboard/stats?range=${encodeURIComponent(range)}`, { method: 'GET' });
    },
    async getUserGrowthData(range = '6m') {
        return await apiClient.request(`/api/app/admin/analytics/user-growth?range=${encodeURIComponent(range)}`, { method: 'GET' });
    },
    async getRoleDistribution() {
        return await apiClient.request('/api/app/admin/analytics/role-distribution', { method: 'GET' });
    },
    async getRecentUsers(limit = 5) {
        return await apiClient.request(`/api/app/admin/users?page=0&size=${limit}`, { method: 'GET' });
    },
    async getSystemHealthOverview() {
        try {
            return await apiClient.request('/api/app/admin/system-health/overview', { method: 'GET' });
        } catch (e) {
            return null;
        }
    },
    async getProfileHealthAnalytics() {
        return await apiClient.request('/api/v1/admin/analytics/profile-health', { method: 'GET' });
    }
};

if (typeof window !== 'undefined') {
    window.adminDashboardApi = adminDashboardApi;
}
