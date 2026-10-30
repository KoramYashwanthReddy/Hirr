import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';



export const recruiterApi = {
    async getDashboard() {
        return await apiClient.request('/api/recruiter/dashboard', { method: 'GET' });
    },

    async getJobs(page = 0, size = 10, query = '', status = '') {
        let url = `/api/recruiter/jobs?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async createJob(jobData) {
        return await apiClient.request('/api/recruiter/jobs', {
            method: 'POST',
            body: jobData
        });
    },

    async updateJob(id, jobData) {
        return await apiClient.request(`/api/recruiter/jobs/${id}`, {
            method: 'PUT',
            body: jobData
        });
    },

    async getApplications(page = 0, size = 10, status = '') {
        let url = `/api/recruiter/applications?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    async updateApplicationStatus(id, status) {
        return await apiClient.request(`/api/recruiter/applications/${id}/status?status=${encodeURIComponent(status)}`, {
            method: 'PUT'
        });
    },

    async getPipeline() {
        return await apiClient.request('/api/recruiter/pipeline', { method: 'GET' });
    },

    async getInterviews(page = 0, size = 10) {
        return await apiClient.request(`/api/recruiter/interviews?page=${page}&size=${size}`, { method: 'GET' });
    },

    async scheduleInterview(interviewData) {
        return await apiClient.request('/api/recruiter/interviews', {
            method: 'POST',
            body: interviewData
        });
    }
};

export const authApi = {
    async getOnboardingStatus() {
        try {
            return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
        } catch { return null; }
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};
