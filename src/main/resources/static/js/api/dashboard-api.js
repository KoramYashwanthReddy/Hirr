import { apiClient } from '../core/api-client.js';

export const dashboardApi = {
    // Dashboard overview
    async getOverview() {
        return await apiClient.request('/api/dashboard/overview', { method: 'GET' });
    },

    async getFunnel() {
        return await apiClient.request('/api/dashboard/funnel', { method: 'GET' });
    },

    async getUpcomingInterviews() {
        return await apiClient.request('/api/dashboard/upcoming-interviews', { method: 'GET' });
    },

    async getRecentApplications() {
        return await apiClient.request('/api/dashboard/recent-applications', { method: 'GET' });
    },

    async getRecentActivity() {
        return await apiClient.request('/api/dashboard/recent-activity', { method: 'GET' });
    },

    // Pipeline Kanban & Applications
    async getPipeline() {
        return await apiClient.request('/api/applications/pipeline', { method: 'GET' });
    },

    async updateStage(applicationId, newStage, notes = '') {
        return await apiClient.request(`/api/applications/${applicationId}/stage`, {
            method: 'PUT',
            body: { status: newStage, notes }
        });
    },

    async createApplication(data) {
        return await apiClient.request('/api/applications', {
            method: 'POST',
            body: data
        });
    },

    async getApplicationById(id) {
        return await apiClient.request(`/api/applications/${id}`, { method: 'GET' });
    },

    async updateApplication(id, data) {
        return await apiClient.request(`/api/applications/${id}`, {
            method: 'PUT',
            body: data
        });
    },

    async deleteApplication(id) {
        return await apiClient.request(`/api/applications/${id}`, { method: 'DELETE' });
    },

    // Interviews
    async getInterviews() {
        return await apiClient.request('/api/interviews', { method: 'GET' });
    },

    async createInterview(data) {
        return await apiClient.request('/api/interviews', {
            method: 'POST',
            body: data
        });
    },

    async updateInterviewStatus(id, status, notes = '') {
        return await apiClient.request(`/api/interviews/${id}/status`, {
            method: 'PATCH',
            body: { status, notes }
        });
    },

    // Analytics
    async getAnalyticsOverview() {
        return await apiClient.request('/api/analytics/overview', { method: 'GET' });
    },

    async getCompanyAnalytics() {
        return await apiClient.request('/api/analytics/company', { method: 'GET' });
    },

    async getLocationAnalytics() {
        return await apiClient.request('/api/analytics/location', { method: 'GET' });
    },

    // Search
    async searchApplications(query) {
        return await apiClient.request(`/api/search/applications?q=${encodeURIComponent(query)}`, { method: 'GET' });
    },

    // Notifications
    async getNotifications() {
        return await apiClient.request('/api/notifications', { method: 'GET' });
    },

    async getUnreadNotificationCount() {
        return await apiClient.request('/api/notifications/unread-count', { method: 'GET' });
    },

    async markNotificationAsRead(id) {
        return await apiClient.request(`/api/notifications/${id}/read`, { method: 'PUT' });
    },

    async markAllNotificationsAsRead() {
        return await apiClient.request('/api/notifications/read-all', { method: 'PUT' });
    },

    // User profile
    async getUserProfile() {
        return await apiClient.request('/api/users/me', { method: 'GET' });
    },

    async updateUserProfile(data) {
        return await apiClient.request('/api/users/me', {
            method: 'PUT',
            body: data
        });
    },

    async changePassword(data) {
        return await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: data
        });
    }
};
