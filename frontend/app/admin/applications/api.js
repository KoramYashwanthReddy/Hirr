import { apiClient } from '/js/core/api-client.js';

export const adminApplicationsApi = {
    async getApplications(page = 0, size = 1000) {
        return await apiClient.request(`/api/app/admin/applications?page=${page}&size=${size}`, { method: 'GET' });
    },

    async getAuditSummary() {
        return await apiClient.request('/api/app/admin/applications/summary', { method: 'GET' });
    },

    async getAuditAnalytics() {
        return await apiClient.request('/api/app/admin/applications/analytics', { method: 'GET' });
    },

    async getApplicationById(id) {
        return await apiClient.request(`/api/app/admin/applications/${id}`, { method: 'GET' });
    },

    async getFullDetails(id) {
        return await apiClient.request(`/api/app/admin/applications/${id}/full-details`, { method: 'GET' });
    },

    async getContactTemplates() {
        return await apiClient.request('/api/app/admin/applications/contact-templates', { method: 'GET' });
    },

    async contactCandidate(id, requestData) {
        return await apiClient.request(`/api/app/admin/applications/${id}/contact`, {
            method: 'POST',
            body: JSON.stringify(requestData)
        });
    },

    async advanceStage(id) {
        return await apiClient.request(`/api/app/admin/applications/${id}/advance-stage`, { method: 'POST' });
    },

    async rejectApplication(id) {
        return await apiClient.request(`/api/app/admin/applications/${id}/reject`, { method: 'POST' });
    },

    async addNote(id, noteText) {
        return await apiClient.request(`/api/app/admin/applications/${id}/add-note?noteText=${encodeURIComponent(noteText)}`, { method: 'POST' });
    },

    async updateApplication(id, data) {
        return await apiClient.request(`/api/app/admin/applications/${id}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    },

    async updateStage(id, stage) {
        return await apiClient.request(`/api/app/admin/applications/${id}/stage`, {
            method: 'PATCH',
            body: JSON.stringify({ stage })
        });
    },

    async assignRecruiter(id, recruiter) {
        return await apiClient.request(`/api/app/admin/applications/${id}/assign`, {
            method: 'PATCH',
            body: JSON.stringify({ recruiter })
        });
    },

    async deleteApplication(id) {
        return await apiClient.request(`/api/app/admin/applications/${id}`, { method: 'DELETE' });
    }
};

if (typeof window !== 'undefined') {
    window.adminApplicationsApi = adminApplicationsApi;
}
