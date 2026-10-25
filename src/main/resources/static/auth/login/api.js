import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const loginApi = {
    async login(email, password) {
        const credentials = (typeof email === 'object') ? email : { email, password };
        const response = await apiClient.request('/api/auth/login', {
            method: 'POST',
            body: credentials
        });
        if (response && response.success && response.data) {
            if (response.data.requiresTwoFactor) {
                return response;
            }
            const { accessToken, refreshToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            if (refreshToken) storage.setRefreshToken(refreshToken);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async refreshToken() {
        const token = storage.getRefreshToken();
        if (!token) throw new Error('No refresh token available');
        const response = await apiClient.request('/api/auth/refresh', {
            method: 'POST',
            body: { refreshToken: token }
        });
        if (response && response.success && response.data) {
            const { accessToken, refreshToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            if (refreshToken) storage.setRefreshToken(refreshToken);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async startOAuth(provider = 'google') {
        return await apiClient.request(`/api/auth/oauth/${provider}/url`, { method: 'GET' });
    },

    async sendOtp(email) {
        return await apiClient.request('/api/auth/send-otp', {
            method: 'POST',
            body: { email }
        });
    },

    async verifyOtp(email, otp) {
        const response = await apiClient.request('/api/auth/verify-otp', {
            method: 'POST',
            body: { email, otp }
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            storage.setToken(accessToken);
            storage.setUser(user);
        }
        return response;
    },

    async getOnboardingStatus() {
        return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
    },

    async getCurrentUser() {
        const response = await apiClient.request('/api/auth/me', { method: 'GET' });
        if (response && response.success && response.data) storage.setUser(response.data);
        return response;
    },

    async logout() {
        try {
            if (storage.getToken()) {
                await apiClient.request('/api/auth/logout', { method: 'POST' });
            }
        } catch (error) {
            console.warn('Server logout did not complete; local credentials will still be cleared.');
        } finally {
            storage.clearAuth();
            window.location.replace('/auth/login/');
        }
    }
};

export const authApi = loginApi;
