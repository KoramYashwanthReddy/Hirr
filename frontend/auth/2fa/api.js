import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const twoFactorApi = {
    async verify(tempToken, code) {
        const response = await apiClient.request('/api/auth/2fa/verify', {
            method: 'POST',
            body: { tempToken, code }
        });
        if (response && response.success && response.data) {
            const { accessToken, user } = response.data;
            if (accessToken) storage.setToken(accessToken);
            if (user) storage.setUser(user);
        }
        return response;
    },

    async resend(tempToken) {
        return await apiClient.request('/api/auth/2fa/resend', {
            method: 'POST',
            body: { tempToken }
        });
    }
};
