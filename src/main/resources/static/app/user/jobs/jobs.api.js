import { apiClient } from '/js/core/api-client.js';

export const jobsApi = {
    async searchJobs(query = '', location = '', page = 0, size = 12) {
        let url = `/api/recruiter/jobs?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        return await apiClient.request(url, { method: 'GET' });
    },
    async applyForJob(jobId, applicationData = {}) {
        return await apiClient.request('/api/applications', {
            method: 'POST',
            body: { jobId, ...applicationData }
        });
    }
};
