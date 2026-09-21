import { apiClient } from '../../js/core/api-client.js';

export const adminReportsApi = {
    async getReportsList() {
        return await apiClient.request('/api/admin/reports', { method: 'GET' });
    },

    async getAnalyticsOverview() {
        return await apiClient.request('/api/analytics/overview', { method: 'GET' });
    },

    async getApplicationTrend(period = '30d') {
        return await apiClient.request(`/api/analytics/applications/trend?period=${period}`, { method: 'GET' });
    },

    async getStatusAnalytics() {
        return await apiClient.request('/api/analytics/applications/status', { method: 'GET' });
    },

    async getCompanyAnalytics(limit = 10) {
        return await apiClient.request(`/api/analytics/applications/companies?limit=${limit}`, { method: 'GET' });
    },

    async getJobTitleAnalytics(limit = 10) {
        return await apiClient.request(`/api/analytics/applications/job-titles?limit=${limit}`, { method: 'GET' });
    },

    async getInterviewAnalytics() {
        return await apiClient.request('/api/analytics/interviews', { method: 'GET' });
    },

    async getSuperAdminAnalytics(subtab = 'overview', timeRange = '30d') {
        try {
            return await apiClient.request(`/api/superadmin/analytics/overview?subtab=${subtab}&timeRange=${timeRange}`, { method: 'GET' });
        } catch (e) {
            const res = await fetch(`/api/superadmin/analytics/overview?subtab=${subtab}&timeRange=${timeRange}`);
            if (res.ok) return await res.json();
            throw e;
        }
    }
};

if (typeof window !== 'undefined') {
    window.adminReportsApi = adminReportsApi;
}
