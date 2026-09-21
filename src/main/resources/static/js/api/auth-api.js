import { apiClient } from '../core/api-client.js';
import { storage } from '../core/storage.js';

export const authApi = {
    async login(email, password) {
        const response = await apiClient.request('/api/auth/login', {
            method: 'POST',
            body: { email, password }
        });

        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            storage.setToken(accessToken);
            storage.setUser(user);
        }

        return response;
    },

    async register(firstName, lastName, email, password) {
        const response = await apiClient.request('/api/auth/register', {
            method: 'POST',
            body: { firstName, lastName, email, password }
        });

        return response;
    },

    async sendOtp(email) {
        const response = await apiClient.request('/api/auth/send-otp', {
            method: 'POST',
            body: { email }
        });
        return response;
    },

    async verifyOtp(email, otpCode) {
        const response = await apiClient.request('/api/auth/verify-otp', {
            method: 'POST',
            body: { email, otpCode }
        });
        return response;
    },

    async getCurrentUser() {
        const response = await apiClient.request('/api/auth/me', {
            method: 'GET'
        });

        if (response && response.success && response.data) {
            storage.setUser(response.data);
        }

        return response;
    },

    async startOAuth(provider) {
        const response = await apiClient.request(`/api/auth/oauth/${provider}`, {
            method: 'GET'
        });
        return response;
    },

    async completeOAuth(provider, code, state) {
        const response = await apiClient.request('/api/auth/oauth/callback', {
            method: 'POST',
            body: { provider: provider.toUpperCase(), code, state }
        });

        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            storage.setToken(accessToken);
            storage.setUser(user);
        }

        return response;
    },

    async forgotPassword(email) {
        const response = await apiClient.request('/api/auth/forgot-password', {
            method: 'POST',
            body: { email }
        });
        return response;
    },

    async resetPassword(email, token, newPassword) {
        const response = await apiClient.request('/api/auth/reset-password', {
            method: 'POST',
            body: { email, token, newPassword }
        });
        return response;
    },

    async logout() {
        try {
            // Notify server (best-effort — we proceed even if this fails)
            await apiClient.request('/api/auth/logout', { method: 'POST' });
        } catch (e) {
            // Ignore backend errors — always clear client-side session
        } finally {
            storage.clearAuth();
            window.location.href = '/login.html';
        }
    },

    async updateProfile(profileData) {
        const response = await apiClient.request('/api/users/me', {
            method: 'PUT',
            body: profileData
        });

        if (response && response.success && response.data) {
            storage.setUser(response.data);
        }

        return response;
    },

    async changePassword(currentPassword, newPassword) {
        const response = await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: { currentPassword, newPassword }
        });

        return response;
    },

    async getActiveSessions() {
        const response = await apiClient.request('/api/auth/sessions', {
            method: 'GET'
        });
        return response;
    },

    async revokeSession(sessionId) {
        const response = await apiClient.request(`/api/auth/sessions/${encodeURIComponent(sessionId)}`, {
            method: 'DELETE'
        });
        return response;
    }
};