import { apiClient } from '/js/core/api-client.js';

export const resetPasswordApi = {
    async resetPassword(email, token, newPassword) {
        return await apiClient.request('/api/auth/reset-password', {
            method: 'POST',
            body: { email, token, newPassword }
        });
    }
};

export const authApi = resetPasswordApi;
