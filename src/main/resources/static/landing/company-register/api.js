import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const companyRegisterApi = {
    async registerCompany(data) {
        const response = await apiClient.request('/api/company/register', {
            method: 'POST',
            body: data
        });
        if (response && response.success && response.data) {
            if (response.data.accessToken) storage.setToken(response.data.accessToken);
            if (response.data.user) storage.setUser(response.data.user);
        }
        return response;
    },

    async checkDomain(domain) {
        return await apiClient.request(`/api/company/register/check-domain?domain=${encodeURIComponent(domain)}`, { method: 'GET' });
    }
};

export const landingApi = companyRegisterApi;
