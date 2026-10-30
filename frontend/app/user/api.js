import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const userApi = {
    // Dashboard APIs
    async getDashboardOverview() {
        return await apiClient.request('/api/dashboard', { method: 'GET' });
    },
    async getDashboardSummary() {
        return await apiClient.request('/api/dashboard/summary', { method: 'GET' });
    },
    async getApplicationAnalytics() {
        return await apiClient.request('/api/dashboard/applications', { method: 'GET' });
    },
    async getUpcomingInterviews(limit = 5) {
        return await apiClient.request(`/api/dashboard/interviews/upcoming?limit=${limit}`, { method: 'GET' });
    },
    async getRecentActivity(limit = 10) {
        return await apiClient.request(`/api/dashboard/recent-activity?limit=${limit}`, { method: 'GET' });
    },

    // Job Applications
    async getMyApplications(page = 0, size = 10, sort = 'createdAt,desc') {
        return await apiClient.request(`/api/applications?page=${page}&size=${size}&sort=${encodeURIComponent(sort)}`, { method: 'GET' });
    },
    async getApplicationById(id) {
        return await apiClient.request(`/api/applications/${id}`, { method: 'GET' });
    },
    async createApplication(data) {
        return await apiClient.request('/api/applications', {
            method: 'POST',
            body: data
        });
    },

    // User Profile & Account
    async getProfile() {
        return await apiClient.request('/api/users/me', { method: 'GET' });
    },
    async updateProfile(profileData) {
        return await apiClient.request('/api/users/me', {
            method: 'PUT',
            body: profileData
        });
    },
    async changePassword(passwordData) {
        return await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: passwordData
        });
    },

    // Notifications & Preferences
    async getNotifications(page = 0, size = 10) {
        return await apiClient.request(`/api/notifications?page=${page}&size=${size}`, { method: 'GET' });
    },
    async getPreferences() {
        return await apiClient.request('/api/preferences', { method: 'GET' });
    },
    async updatePreferences(prefs) {
        return await apiClient.request('/api/preferences', {
            method: 'PUT',
            body: prefs
        });
    }
};

export const authApi = {
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};
