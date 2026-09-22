import { apiClient } from '/js/core/api-client.js';

export const deviceTrustApi = {
    getDeviceInfo() {
        return apiClient.request('/api/auth/device-trust/info', { method: 'GET' });
    },

    trustDevice(trustChoice, rememberDays = 30, deviceId = null, deviceName = null) {
        return apiClient.request('/api/auth/device-trust/trust', {
            method: 'POST',
            body: { deviceId, deviceName, trustChoice, rememberDays }
        });
    }
};
