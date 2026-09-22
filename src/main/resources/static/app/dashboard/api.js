import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const dashboardApi = {
    async getOverview() { return await apiClient.request('/api/dashboard/overview', { method: 'GET' }); },
    async getFunnel() { return await apiClient.request('/api/dashboard/funnel', { method: 'GET' }); },
    async getUpcomingInterviews() { return await apiClient.request('/api/dashboard/upcoming-interviews', { method: 'GET' }); },
    async getRecentApplications() { return await apiClient.request('/api/dashboard/recent-applications', { method: 'GET' }); },
    async getRecentActivity() { return await apiClient.request('/api/dashboard/recent-activity', { method: 'GET' }); },

    async getPipeline() { return await apiClient.request('/api/applications/pipeline', { method: 'GET' }); },
    async updateStage(id, newStage, notes = '') {
        return await apiClient.request(`/api/applications/${id}/stage`, { method: 'PUT', body: { status: newStage, notes } });
    },
    async createApplication(data) { return await apiClient.request('/api/applications', { method: 'POST', body: data }); },
    async getApplicationById(id) { return await apiClient.request(`/api/applications/${id}`, { method: 'GET' }); },
    async updateApplication(id, data) { return await apiClient.request(`/api/applications/${id}`, { method: 'PUT', body: data }); },
    async deleteApplication(id) { return await apiClient.request(`/api/applications/${id}`, { method: 'DELETE' }); },

    async getInterviews() { return await apiClient.request('/api/interviews', { method: 'GET' }); },
    async createInterview(data) { return await apiClient.request('/api/interviews', { method: 'POST', body: data }); },
    async updateInterviewStatus(id, status, notes = '') {
        return await apiClient.request(`/api/interviews/${id}/status`, { method: 'PATCH', body: { status, notes } });
    },

    async getNotifications() { return await apiClient.request('/api/notifications', { method: 'GET' }); },
    async getUnreadNotificationCount() { return await apiClient.request('/api/notifications/unread-count', { method: 'GET' }); },
    async markNotificationAsRead(id) { return await apiClient.request(`/api/notifications/${id}/read`, { method: 'PUT' }); },
    async markAllNotificationsAsRead() { return await apiClient.request('/api/notifications/read-all', { method: 'PUT' }); },

    getUserProfile() { return storage.getUser(); },
    async updateUserProfile(data) {
        const res = await apiClient.request('/api/users/me', { method: 'PUT', body: data });
        if (res && res.data) storage.setUser(res.data);
        return res;
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};

export const authApi = {
    async getOnboardingStatus() {
        try {
            return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
        } catch { return null; }
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};

export const onboardingApi = {
    async getStatus() {
        try { return await apiClient.request('/api/users/me/onboarding', { method: 'GET' }); } catch { return null; }
    },
    async getProfileCompletion() {
        try { return await apiClient.request('/api/users/me/onboarding/completion', { method: 'GET' }); } catch { return null; }
    }
};
