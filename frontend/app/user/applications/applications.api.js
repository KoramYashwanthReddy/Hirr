import { apiClient } from '/js/core/api-client.js';

export const applicationsApi = {
    async getMyApplications(page = 0, size = 10, sort = 'createdAt,desc') {
        return await apiClient.request(`/api/applications?page=${page}&size=${size}&sort=${encodeURIComponent(sort)}`, { method: 'GET' });
    },
    async getApplicationDetails(id) {
        return await apiClient.request(`/api/applications/${id}`, { method: 'GET' });
    },
    async getApplicationTransparency(id) {
        return await apiClient.request(`/api/v1/applications/${id}/transparency`, { method: 'GET' });
    },
    async getApplicationTimeline(id, page, size) {
        let url = `/api/v1/applications/${id}/timeline`;
        if (page !== undefined && size !== undefined) {
            url += `?page=${page}&size=${size}`;
        }
        return await apiClient.request(url, { method: 'GET' });
    },
    async getApplicationCommitments(id) {
        return await apiClient.request(`/api/v1/applications/${id}/commitments`, { method: 'GET' });
    },
    async getApplicationNextSteps(id) {
        return await apiClient.request(`/api/v1/applications/${id}/next-steps`, { method: 'GET' });
    },
    async getApplicationDeadlines(id) {
        return await apiClient.request(`/api/v1/applications/${id}/deadlines`, { method: 'GET' });
    },
    async withdrawApplication(id) {
        return await apiClient.request(`/api/applications/${id}/withdraw`, { method: 'POST' });
    }
};
