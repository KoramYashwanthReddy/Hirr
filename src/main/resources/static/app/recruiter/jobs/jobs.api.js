import { apiClient } from '/js/core/api-client.js';

/**
 * Standardized Recruiter Jobs API Client
 * Interacts with authoritative backend /api/recruiter/jobs endpoints.
 */
export const jobsApi = {
    async getJobs(params = {}) {
        const query = new URLSearchParams(params).toString();
        const res = await apiClient.request(`/api/recruiter/jobs${query ? '?' + query : ''}`);
        const content = res?.data?.content || res?.data || (Array.isArray(res) ? res : []);
        return content.map(j => ({
            id: j.id != null ? String(j.id) : (j.reqCode || 'JOB-N/A'),
            rawId: j.id,
            reqCode: j.reqCode,
            title: j.title || 'Untitled Role',
            dept: j.department || 'General',
            location: j.location || 'Remote',
            type: j.employmentType || 'Full-time',
            apps: j.applicationsCount != null ? j.applicationsCount : 0,
            shortlisted: 0,
            interviews: 0,
            status: j.status ? (j.status.charAt(0).toUpperCase() + j.status.slice(1).toLowerCase()) : 'Active',
            rawStatus: j.status || 'ACTIVE',
            created: j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently')
        }));
    },

    async createJob(jobData) {
        return await apiClient.request('/api/recruiter/jobs', {
            method: 'POST',
            body: jobData
        });
    },

    async updateJobStatus(jobId, status) {
        const targetStatus = status.toUpperCase();
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/status`, {
            method: 'PATCH',
            body: { status: targetStatus }
        });
    }
};
