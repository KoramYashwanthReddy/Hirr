import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const onboardingApi = {
    async getStatus() {
        return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
    },

    async saveAbout(data) {
        return await apiClient.request('/api/users/me/onboarding/about', { method: 'PUT', body: data });
    },

    async saveExperience(data) {
        return await apiClient.request('/api/users/me/onboarding/experience', { method: 'PUT', body: data });
    },

    async saveSkills(data) {
        return await apiClient.request('/api/users/me/onboarding/skills', { method: 'PUT', body: data });
    },

    async saveJobPreferences(data) {
        return await apiClient.request('/api/users/me/onboarding/job-preferences', { method: 'PUT', body: data });
    },

    async saveCareerGoals(data) {
        return await apiClient.request('/api/users/me/onboarding/career-goals', { method: 'PUT', body: data });
    },

    async complete() {
        return await apiClient.request('/api/users/me/onboarding/complete', { method: 'POST' });
    },

    async getProfileCompletion() {
        return await apiClient.request('/api/users/me/profile-completion', { method: 'GET' });
    },

    async searchSkills(query) {
        const q = query ? encodeURIComponent(query.trim()) : '';
        return await apiClient.request(`/api/skills/search?q=${q}`, { method: 'GET' });
    },

    getCurrentUser() {
        return storage.getUser();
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
