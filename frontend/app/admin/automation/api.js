import { apiClient } from '/js/core/api-client.js';

export const adminAutomationApi = {
    async getAutomationRules() {
        return await apiClient.request('/api/app/admin/automations', { method: 'GET' });
    },

    async getAutomationStats() {
        return await apiClient.request('/api/app/admin/automations/stats', { method: 'GET' });
    },

    async createAutomationRule(data) {
        return await apiClient.request('/api/app/admin/automations', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async getAutomationRuleById(id) {
        return await apiClient.request(`/api/app/admin/automations/${id}`, { method: 'GET' });
    },

    async toggleAutomationRuleStatus(id, enabled) {
        return await apiClient.request(`/api/app/admin/automations/${id}/${enabled ? 'enable' : 'disable'}`, {
            method: 'POST'
        });
    },

    async deleteAutomationRule(id) {
        return await apiClient.request(`/api/app/admin/automations/${id}`, {
            method: 'DELETE'
        });
    },

    async retryAutomationExecution(id) {
        return await apiClient.request(`/api/app/admin/automations/executions/${id}/retry`, {
            method: 'POST'
        });
    },

    async getAutomationExecutions(page = 0, size = 50) {
        return await apiClient.request(`/api/app/admin/automations/executions?page=${page}&size=${size}`, { method: 'GET' });
    }
};

if (typeof window !== 'undefined') {
    window.adminAutomationApi = adminAutomationApi;
}
