import { apiClient } from '/js/core/api-client.js';

export const adminInterviewsApi = {
    async getInterviews(page = 0, size = 10) {
        return await apiClient.request(`/api/app/admin/interviews?page=${page}&size=${size}`, { method: 'GET' });
    },

    async getInterviewSummary() {
        return await apiClient.request('/api/app/admin/interviews/summary', { method: 'GET' });
    },

    async getInterviewById(id) {
        return await apiClient.request(`/api/app/admin/interviews/${id}`, { method: 'GET' });
    }
};

if (typeof window !== 'undefined') {
    window.adminInterviewsApi = adminInterviewsApi;
}
