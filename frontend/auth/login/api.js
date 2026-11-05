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
            if (accessToken) {
                storage.setToken(accessToken);
                localStorage.setItem('hyrr_access_token', accessToken);
                localStorage.setItem('token', accessToken);
            }
            if (refreshToken) {
                storage.setRefreshToken(refreshToken);
                localStorage.setItem('hyrr_refresh_token', refreshToken);
            }
            if (user) {
                storage.setUser(user);
                localStorage.setItem('hyrr_user_data', JSON.stringify(user));
                localStorage.setItem('user', JSON.stringify(user));
            }
        }
        return response;
    },

    async refreshToken() {
        const token = storage.getRefreshToken() || localStorage.getItem('hyrr_refresh_token');
        if (!token) throw new Error('No refresh token available');
        const response = await apiClient.request('/api/auth/refresh', {
            method: 'POST',
            body: { refreshToken: token }
        });
        if (response && response.success && response.data) {
            const { accessToken, refreshToken, user } = response.data;
            if (accessToken) {
                storage.setToken(accessToken);
                localStorage.setItem('hyrr_access_token', accessToken);
                localStorage.setItem('token', accessToken);
            }
            if (refreshToken) {
                storage.setRefreshToken(refreshToken);
                localStorage.setItem('hyrr_refresh_token', refreshToken);
            }
            if (user) {
                storage.setUser(user);
                localStorage.setItem('hyrr_user_data', JSON.stringify(user));
                localStorage.setItem('user', JSON.stringify(user));
            }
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
            body: { email, otpCode: otp, otp }
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            if (accessToken) {
                storage.setToken(accessToken);
                localStorage.setItem('hyrr_access_token', accessToken);
                localStorage.setItem('token', accessToken);
            }
            if (user) {
                storage.setUser(user);
                localStorage.setItem('hyrr_user_data', JSON.stringify(user));
                localStorage.setItem('user', JSON.stringify(user));
            }
        }
        return response;
    },

    async getOnboardingStatus() {
        return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
    },

    async getCurrentUser() {
        const response = await apiClient.request('/api/auth/me', { method: 'GET' });
        if (response && response.success && response.data) {
            storage.setUser(response.data);
            localStorage.setItem('hyrr_user_data', JSON.stringify(response.data));
            localStorage.setItem('user', JSON.stringify(response.data));
        }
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
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('token');
            localStorage.removeItem('hyrr_refresh_token');
            localStorage.removeItem('hyrr_user_data');
            localStorage.removeItem('user');
            window.location.replace('/auth/login/');
        }
    }
};

export const authApi = loginApi;
