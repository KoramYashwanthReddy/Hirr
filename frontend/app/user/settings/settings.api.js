import { apiClient } from '/js/core/api-client.js';

export const settingsApi = {
    async getPreferences() {
        try {
            return await apiClient.request('/api/preferences', { method: 'GET' });
        } catch (err) {
            console.warn('Failed to load user preferences from backend, using fallback state:', err);
            return null;
        }
    },

    async updatePreferences(data) {
        return await apiClient.request('/api/preferences', {
            method: 'PATCH',
            body: data
        });
    },

    async changePassword(passwordData) {
        return await apiClient.request('/api/users/me/password', {
            method: 'PUT',
            body: passwordData
        });
    },

    async getTwoFactorStatus() {
        return await apiClient.request('/api/auth/2fa/status', { method: 'GET' });
    },

    async beginTwoFactorEnrollment(password) {
        return await apiClient.request('/api/auth/2fa/enable', {
            method: 'POST',
            body: { password }
        });
    },

    async confirmTwoFactorEnrollment(code) {
        return await apiClient.request('/api/auth/2fa/enable/verify', {
            method: 'POST',
            body: { code }
        });
    },

    async beginTwoFactorDisable(password) {
        return await apiClient.request('/api/auth/2fa/disable', {
            method: 'POST',
            body: { password }
        });
    },

    async confirmTwoFactorDisable(code) {
        return await apiClient.request('/api/auth/2fa/disable/verify', {
            method: 'POST',
            body: { code }
        });
    },

    async passkeyOptions(password, proof) {
        return apiClient.request('/api/auth/2fa/authenticators/passkey/options', { method: 'POST', body: { password, proof } });
    },
    async registerKey(body) {
        return apiClient.request('/api/auth/2fa/authenticators/passkey/verify', { method: 'POST', body });
    },
    async stepOptions(action) {
        return apiClient.request('/api/auth/2fa/step-up/options?action=' + encodeURIComponent(action), { method: 'POST', body: {} });
    },
    async beginTotpEnrollment(password, proof, displayName = 'Authenticator app') {
        return apiClient.request('/api/auth/2fa/authenticators/totp/enroll', { method: 'POST', body: { password, displayName, proof } });
    },
    async confirmTotpEnrollment(code) {
        return apiClient.request('/api/auth/2fa/authenticators/totp/verify', { method: 'POST', body: { code } });
    },
    async getAuthenticators() {
        return apiClient.request('/api/auth/2fa/authenticators', { method: 'GET' });
    },
    async revokeAuthenticator(credentialRef, password, proof) {
        return apiClient.request(`/api/auth/2fa/authenticators/${encodeURIComponent(credentialRef)}`, { method: 'DELETE', body: { password, proof } });
    },
    async regenerateRecoveryCodes(password, proof) {
        return apiClient.request('/api/auth/2fa/recovery-codes', { method: 'POST', body: { password, proof } });
    },

    async hibernateAccount(hibernateData) {
        return await apiClient.request('/api/preferences', {
            method: 'PATCH',
            body: {
                hibernated: true,
                hibernateReason: hibernateData.reason || 'Other',
                hibernateFeedback: hibernateData.feedback || ''
            }
        });
    },

    // Module 16: Consent & Data Lifecycle APIs
    async getConsents() {
        return await apiClient.request('/api/profile/consents', { method: 'GET' });
    },

    async updateConsents(preferences) {
        return await apiClient.request('/api/profile/consents', {
            method: 'PUT',
            body: { preferences }
        });
    },

    async getConsentHistory() {
        return await apiClient.request('/api/profile/consents/history', { method: 'GET' });
    },

    async getDataInventory() {
        return await apiClient.request('/api/profile/data-inventory', { method: 'GET' });
    },

    async requestDataExport() {
        return await apiClient.request('/api/profile/data-export', { method: 'POST' });
    },

    async getDataExports() {
        return await apiClient.request('/api/profile/data-export', { method: 'GET' });
    },

    async getDeletionStatus() {
        return await apiClient.request('/api/profile/deletion-requests', { method: 'GET' });
    },

    async closeAccount(reason, confirmationPassword) {
        return await apiClient.request('/api/profile/deletion-requests', {
            method: 'POST',
            body: {
                reason: reason || 'User requested account closure',
                confirmationPassword: confirmationPassword || null
            }
        });
    },

    async cancelDeletionRequest() {
        return await apiClient.request('/api/profile/deletion-requests/cancel', {
            method: 'POST'
        });
    },

    async submitCorrectionRequest(data) {
        return await apiClient.request('/api/profile/correction-requests', {
            method: 'POST',
            body: data
        });
    },

    async getPrivacyRequests() {
        return await apiClient.request('/api/profile/privacy-requests', { method: 'GET' });
    }
};
