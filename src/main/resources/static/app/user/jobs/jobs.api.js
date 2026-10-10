import { apiClient } from '/js/core/api-client.js';

export const jobsApi = {
    async searchJobs(query = '', location = '', page = 0, size = 50) {
        let url = `/api/jobs?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        if (location) url += `&location=${encodeURIComponent(location)}`;
        return await apiClient.request(url, { method: 'GET' });
    },
    async getJobById(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}`, { method: 'GET' });
    },
    async getJobStats() {
        return await apiClient.request('/api/jobs/stats', { method: 'GET' });
    },
    async applyForJob(jobId, applicationData = {}) {
        return await apiClient.request('/api/applications', {
            method: 'POST',
            body: { jobId, ...applicationData }
        });
    },
    async getJobPreferences() {
        return await apiClient.request('/api/users/me/job-preferences', { method: 'GET' });
    },
    async saveJobPreferences(data) {
        return await apiClient.request('/api/users/me/job-preferences', {
            method: 'PUT',
            body: data
        });
    },
    async deleteJobPreferences() {
        return await apiClient.request('/api/users/me/job-preferences', { method: 'DELETE' });
    },
    async getJobAlerts() {
        return await apiClient.request('/api/users/me/job-alerts', { method: 'GET' });
    },
    async createJobAlert(data) {
        return await apiClient.request('/api/users/me/job-alerts', {
            method: 'POST',
            body: data
        });
    },
    async updateJobAlert(id, data) {
        return await apiClient.request(`/api/users/me/job-alerts/${id}`, {
            method: 'PUT',
            body: data
        });
    },
    async deleteJobAlert(id) {
        return await apiClient.request(`/api/users/me/job-alerts/${id}`, { method: 'DELETE' });
    },
    async getDashboardSummary() {
        return await apiClient.request('/api/dashboard/summary', { method: 'GET' });
    },
    async getApplications() {
        return await apiClient.request('/api/applications', { method: 'GET' });
    }
};
