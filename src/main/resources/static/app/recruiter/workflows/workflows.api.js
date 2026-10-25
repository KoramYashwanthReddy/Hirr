import { apiClient } from '/js/core/api-client.js';

export const workflowsApi = {
    async getCatalog() {
        const res = await apiClient.request('/api/v1/workflows/catalog');
        return (res && res.data) ? res.data : res;
    },

    async listWorkflows() {
        const res = await apiClient.request('/api/v1/workflows');
        return (res && res.data) ? res.data : res;
    },

    async getWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}`);
        return (res && res.data) ? res.data : res;
    },

    async createWorkflow(payload) {
        const res = await apiClient.request('/api/v1/workflows', {
            method: 'POST',
            body: payload
        });
        return (res && res.data) ? res.data : res;
    },

    async updateWorkflow(id, payload) {
        const res = await apiClient.request(`/api/v1/workflows/${id}`, {
            method: 'PUT',
            body: payload
        });
        return (res && res.data) ? res.data : res;
    },

    async validateWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/validate`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async activateWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/activate`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async pauseWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/pause`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async resumeWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/resume`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async archiveWorkflow(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/archive`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async getExecutions(id) {
        const res = await apiClient.request(`/api/v1/workflows/${id}/executions`);
        return (res && res.data) ? res.data : res;
    },

    async retryExecution(workflowId, executionId) {
        const res = await apiClient.request(`/api/v1/workflows/${workflowId}/executions/${executionId}/retry`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    },

    async cancelExecution(workflowId, executionId) {
        const res = await apiClient.request(`/api/v1/workflows/${workflowId}/executions/${executionId}/cancel`, {
            method: 'POST'
        });
        return (res && res.data) ? res.data : res;
    }
};
