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
    },
    async getRecommendedJobs(params = {}, legacySize = 20) {
        let queryParams = new URLSearchParams();
        if (typeof params === 'number') {
            queryParams.append('page', params);
            queryParams.append('size', legacySize);
        } else if (params && typeof params === 'object') {
            Object.keys(params).forEach(k => {
                if (params[k] !== undefined && params[k] !== null && params[k] !== '') {
                    queryParams.append(k, params[k]);
                }
            });
            if (!queryParams.has('page')) queryParams.append('page', 0);
            if (!queryParams.has('size')) queryParams.append('size', 20);
        } else {
            queryParams.append('page', 0);
            queryParams.append('size', 20);
        }
        return await apiClient.request(`/api/v1/recommendations/jobs?${queryParams.toString()}`, { method: 'GET' });
    },
    async trackImpressions(impressions, batchId = null) {
        return await apiClient.request('/api/v1/recommendations/tracking/impressions/batch', {
            method: 'POST',
            body: { impressions, batchId, sourcePlacement: 'JOBS_FEED' }
        });
    },
    async trackActivity(activityData) {
        return await apiClient.request('/api/v1/recommendations/tracking/activities', {
            method: 'POST',
            body: activityData
        });
    },
    async getCareerSkillMatch(jobId) {
        return await apiClient.request(`/api/v1/recommendations/career-intelligence/jobs/${jobId}/match`, { method: 'GET' });
    },
    async getCareerSummary() {
        return await apiClient.request('/api/v1/recommendations/career-intelligence/me', { method: 'GET' });
    },
    async submitRecommendationFeedback(feedbackData) {
        return await apiClient.request('/api/v1/recommendations/feedback', {
            method: 'POST',
            body: feedbackData
        });
    },
    async dismissRecommendation(dismissalData) {
        return await apiClient.request('/api/v1/recommendations/feedback/dismiss', {
            method: 'POST',
            body: dismissalData
        });
    },
    async restoreRecommendationDismissal(category, targetId) {
        return await apiClient.request(`/api/v1/recommendations/feedback/restore?category=${encodeURIComponent(category)}&targetId=${targetId}`, {
            method: 'POST'
        });
    },
    async getDismissalStatus(category, targetId) {
        return await apiClient.request(`/api/v1/recommendations/feedback/status/${encodeURIComponent(category)}/${targetId}`, {
            method: 'GET'
        });
    },
    async getSuppressedRecommendations(category = 'JOBS') {
        return await apiClient.request(`/api/v1/recommendations/feedback/suppressed?category=${encodeURIComponent(category)}`, {
            method: 'GET'
        });
    },
    async getSimilarJobs(jobId, page = 0, size = 10) {
        return await apiClient.request(`/api/v1/recommendations/jobs/${jobId}/similar?page=${page}&size=${size}`, {
            method: 'GET'
        });
    },
    async getAlternativeOpportunities(jobId = null, reason = null, page = 0, size = 10) {
        let url = jobId 
            ? `/api/v1/recommendations/jobs/${jobId}/alternatives?page=${page}&size=${size}`
            : `/api/v1/recommendations/jobs/alternatives?page=${page}&size=${size}`;
        if (reason) url += `&reason=${encodeURIComponent(reason)}`;
        return await apiClient.request(url, {
            method: 'GET'
        });
    },
    async saveJob(jobId) {
        return await apiClient.request(`/api/v1/recommendations/jobs/${jobId}/save`, {
            method: 'POST'
        });
    },
    async unsaveJob(jobId) {
        return await apiClient.request(`/api/v1/recommendations/jobs/${jobId}/save`, {
            method: 'DELETE'
        });
    },
    async getSavedJobs(page = 0, size = 20) {
        return await apiClient.request(`/api/v1/recommendations/jobs/saved?page=${page}&size=${size}`, {
            method: 'GET'
        });
    }
};
