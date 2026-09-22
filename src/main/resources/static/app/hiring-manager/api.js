import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';



export const hiringManagerApi = {
    async getDashboard() {
        return await apiClient.request('/api/hiring-manager/dashboard', { method: 'GET' });
    },

    async getPositions(page = 0, size = 10) {
        return await apiClient.request(`/api/hiring-manager/positions?page=${page}&size=${size}`, { method: 'GET' });
    },

    async getApplications(page = 0, size = 10, status = '') {
        let url = `/api/hiring-manager/applications?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async submitDecision(applicationId, status, feedback) {
        return await apiClient.request(`/api/hiring-manager/applications/${applicationId}/decision`, {
            method: 'PUT',
            body: { status, feedback }
        });
    },

    async getEvaluations(applicationId) {
        return await apiClient.request(`/api/hiring-manager/applications/${applicationId}/evaluations`, { method: 'GET' });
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
