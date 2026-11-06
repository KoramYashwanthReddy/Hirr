import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const oauthCallbackApi = {
    async completeOAuth(provider, code, state) {
        const response = await apiClient.request(`/api/auth/oauth/${provider}/callback?code=${encodeURIComponent(code)}&state=${encodeURIComponent(state)}`, {
            method: 'GET',
            timeout: 30000
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async processOAuth(code, provider = 'google') {
        const response = await apiClient.request(`/api/auth/oauth/${provider}/callback`, {
            method: 'POST',
            timeout: 30000,
            body: { code }
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async getOnboardingStatus() {
        return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
    }
};

export const authApi = oauthCallbackApi;
