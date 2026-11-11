import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const registerApi = {
    async register(firstName, lastName, email, password) {
        let userData;
        if (typeof firstName === 'object') {
            userData = { ...firstName };
        } else {
            userData = { firstName, lastName, email, password };
        }

        // Module 16: Preserve referral context during registration handoff
        if (!userData.referralToken && typeof window !== 'undefined') {
            try {
                const refFromUrl = new URLSearchParams(window.location.search).get('ref');
                const refFromSession = window.sessionStorage ? window.sessionStorage.getItem('hyrr_ref_token') : null;
                if (refFromUrl || refFromSession) {
                    userData.referralToken = refFromUrl || refFromSession;
                }
            } catch (ignored) {}
        }
        const response = await apiClient.request('/api/auth/register', {
            method: 'POST',
            body: userData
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

    async login(email, password) {
        const credentials = (typeof email === 'object') ? email : { email, password };
        const response = await apiClient.request('/api/auth/login', {
            method: 'POST',
            body: credentials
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

    async sendOtp(email) {
        return await apiClient.request('/api/auth/send-otp', {
            method: 'POST',
            body: { email }
        });
    },

    async startOAuth(provider = 'google') {
        return await apiClient.request(`/api/auth/oauth/${provider}/url`, { method: 'GET' });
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
    }
};

export const authApi = registerApi;
