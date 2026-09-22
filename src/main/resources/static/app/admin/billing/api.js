import { apiClient } from '/js/core/api-client.js';

export const adminBillingApi = {
    async getBillingSubscriptions() {
        return await apiClient.request('/api/app/admin/billing/subscriptions', { method: 'GET' }).catch(() => null);
    },
    async getBillingStats() {
        return await apiClient.request('/api/app/admin/billing/stats', { method: 'GET' }).catch(() => null);
    }
};

if (typeof window !== 'undefined') {
    window.adminBillingApi = adminBillingApi;
}
