import { apiClient } from '/js/core/api-client.js';

export const forgotPasswordApi = {
    async forgotPassword(email) {
        return await apiClient.request('/api/auth/forgot-password', {
            method: 'POST',
            body: { email }
        });
    }
};

export const authApi = forgotPasswordApi;
