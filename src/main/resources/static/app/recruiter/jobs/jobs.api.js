import { apiClient } from '/js/core/api-client.js';

export const jobsApi = {
    async getJobs(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/jobs?${query}`);
        } catch (e) {
            return [
                { id: 'JOB-101', title: 'Java Backend Developer', dept: 'Engineering', location: 'Hyderabad', type: 'Full-time', apps: 42, shortlisted: 14, interviews: 6, status: 'Active', created: '2026-09-15' },
                { id: 'JOB-102', title: 'Senior Frontend Engineer', dept: 'Product', location: 'Bangalore', type: 'Full-time', apps: 28, shortlisted: 8, interviews: 4, status: 'Active', created: '2026-09-20' },
                { id: 'JOB-103', title: 'DevOps & Cloud Specialist', dept: 'Infrastructure', location: 'Remote', type: 'Full-time', apps: 19, shortlisted: 5, interviews: 2, status: 'Active', created: '2026-09-22' },
                { id: 'JOB-104', title: 'UX/UI Product Designer', dept: 'Design', location: 'Mumbai', type: 'Contract', apps: 15, shortlisted: 3, interviews: 1, status: 'Paused', created: '2026-08-30' },
                { id: 'JOB-105', title: 'QA Automation Engineer', dept: 'Quality', location: 'Hyderabad', type: 'Full-time', apps: 34, shortlisted: 11, interviews: 5, status: 'Closed', created: '2026-08-10' }
            ];
        }
    },

    async createJob(jobData) {
        try {
            return await apiClient.request('/api/recruiter/jobs', { method: 'POST', body: jobData });
        } catch (e) {
            return { success: true, id: `JOB-${Date.now()}`, ...jobData };
        }
    },

    async updateJobStatus(jobId, status) {
        try {
            return await apiClient.request(`/api/recruiter/jobs/${jobId}/status`, { method: 'PATCH', body: { status } });
        } catch (e) {
            return { success: true, jobId, status };
        }
    }
};
