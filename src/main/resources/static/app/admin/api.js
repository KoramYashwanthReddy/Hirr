import { storage } from '/js/core/storage.js';
import { apiClient } from '/js/core/api-client.js';
// Admin Core API
export const adminApi = {
    async getStatus() {
        const res = await fetch('/api/app/admin/system-health/status');
        return res.json();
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
