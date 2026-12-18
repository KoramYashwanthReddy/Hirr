/**
 * HirrApp Authentication Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 */

import { httpClient } from '../http-client.js';
import { storage } from '../../core/storage.js';
import { authManager } from '../auth-manager.js';

export const authAdapter = {
    async login(email, password) {
        const credentials = (typeof email === 'object') ? email : { email, password };
        const response = await httpClient.post('/api/auth/login', credentials, {
            skipAuthRefresh: true
        });

        if (response && response.success && response.data) {
            const { accessToken, user, requiresTwoFactor } = response.data;
            if (!requiresTwoFactor) {
                if (accessToken) storage.setToken(accessToken);
                storage.setRefreshToken(null);
                if (user) storage.setUser(user);
                authManager.notify('logged-in', { user });
            }
        }
        return response;
    },

    async register(userData) {
        const response = await httpClient.post('/api/auth/register', userData, {
            skipAuthRefresh: true
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            storage.setRefreshToken(null);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async refreshToken() {
        return await authManager.refreshToken();
    },

    async logout() {
        return await authManager.logout();
    },

    async getCurrentUser() {
        return await httpClient.get('/api/auth/me');
    },

    async startOAuth(provider) {
        return await httpClient.get(`/api/auth/oauth/${encodeURIComponent(provider)}/url`, {
            skipAuthRefresh: true
        });
    },

    async startOAuthLink(provider) {
        return await httpClient.get(`/api/auth/oauth/${encodeURIComponent(provider)}/url?intent=LINK`);
    },

    async consumeOAuthHandoff(provider) {
        const response = await httpClient.post(`/api/auth/oauth/${encodeURIComponent(provider)}/handoff`, {}, {
            skipAuthRefresh: true
        });
        const result = response?.data;
        if (response?.success && result?.intent === 'LOGIN' && result.authentication) {
            if (result.authentication.requiresTwoFactor) {
                sessionStorage.setItem('hyrr_2fa_temp_token', result.authentication.tempToken || '');
                sessionStorage.setItem('hyrr_2fa_email', result.authentication.twoFactorEmail || '');
                sessionStorage.setItem('hyrr_2fa_method', result.authentication.twoFactorMethod || 'EMAIL_OTP');
            } else {
                const { accessToken, user } = result.authentication;
                if (accessToken) storage.setToken(accessToken);
                storage.setRefreshToken(null);
                if (user) storage.setUser(user);
                authManager.notify('logged-in', { user });
            }
        }
        return response;
    },

    async handleOAuthCallback(provider, code, state) {
        const query = new URLSearchParams({ code, ...(state ? { state } : {}) });
        const response = await httpClient.post(
            `/api/auth/oauth/${encodeURIComponent(provider)}/callback?${query.toString()}`,
            {},
            { skipAuthRefresh: true }
        );
        if (response && response.success && response.data && !response.data.requiresTwoFactor) {
            const { accessToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            storage.setRefreshToken(null);
            if (user) storage.setUser(user);
            authManager.notify('logged-in', { user });
        }
        return response;
    },

    async forgotPassword(email) {
        return await httpClient.post('/api/auth/forgot-password', { email }, { skipAuthRefresh: true });
    },

    async resetPassword(token, newPassword) {
        return await httpClient.post('/api/auth/reset-password', { token, newPassword }, { skipAuthRefresh: true });
    },

    async getSessions() {
        return await httpClient.get('/api/auth/sessions');
    },

    async revokeSession(sessionId) {
        return await httpClient.delete(`/api/auth/sessions/${encodeURIComponent(sessionId)}`);
    },

    async revokeAllOtherSessions() {
        return await httpClient.delete('/api/auth/sessions');
    },

    async getTrustedDevices() {
        return await httpClient.get('/api/auth/trusted-devices');
    },

    async getDeviceInfo() {
        return await httpClient.get('/api/auth/device-info');
    },

    async updateDeviceTrust(rememberDevice) {
        return await httpClient.post('/api/auth/device-trust/trust', {
            trustChoice: rememberDevice ? 'TRUST' : 'DONT_TRUST',
            rememberDays: 30
        });
    },

    async revokeTrustedDevice(deviceId) {
        return await httpClient.delete(`/api/auth/trusted-devices/${encodeURIComponent(deviceId)}`);
    },

    async revokeAllTrustedDevices() {
        return await httpClient.delete('/api/auth/trusted-devices');
    }
};
