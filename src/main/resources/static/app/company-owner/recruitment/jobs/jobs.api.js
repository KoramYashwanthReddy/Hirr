// ==================================================
// COMPANY OWNER RECRUITMENT - JOBS API
// Location: company-owner/recruitment/jobs/jobs.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const jobsApi = {
    /**
     * Get user memberships to determine company context
     */
    async getMyMemberships() {
        try {
            return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Get current logged-in user from storage
     */
    getCurrentUser() {
        try {
            const user = storage.getUser();
            return typeof user === 'string' ? JSON.parse(user) : user;
        } catch (e) {
            return { name: 'Bhopal R.', role: 'COMPANY_OWNER' };
        }
    },

    /**
     * Get company jobs list with search and filters
     */
    async getJobs(companyId, params = {}) {
        const query = new URLSearchParams();
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.department) query.append('department', params.department);
        if (params.location) query.append('location', params.location);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const qs = query.toString();
        const url = `/api/company/${companyId}/jobs${qs ? '?' + qs : ''}`;
        try {
            return await apiClient.request(url, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Get job metrics and stats
     */
    async getJobStats(companyId) {
        try {
            if (!companyId) return null;
            return await apiClient.request(`/api/company/${companyId}/jobs/stats`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Get single job details
     */
    async getJobDetails(companyId, jobId) {
        try {
            if (!companyId || !jobId) return null;
            return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Create new job posting
     */
    async createJob(companyId, jobData) {
        return await apiClient.request(`/api/company/${companyId}/jobs`, {
            method: 'POST',
            body: jobData
        });
    },

    /**
     * Update job status (e.g. ACTIVE, DRAFT, CLOSED)
     */
    async updateJobStatus(companyId, jobId, status) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/status`, {
            method: 'PATCH',
            body: { status }
        });
    },

    /**
     * Delete job posting
     */
    async deleteJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, {
            method: 'DELETE'
        });
    },

    /**
     * Get candidate applications list
     */
    async getApplications(params = {}) {
        const query = new URLSearchParams();
        if (params.jobId) query.append('jobId', params.jobId);
        if (params.search) query.append('search', params.search);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const qs = query.toString();
        const url = `/api/admin/applications${qs ? '?' + qs : ''}`;
        try {
            return await apiClient.request(url, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },


    /**
     * Generate share link & track job sharing backend event
     */
    async generateShareLink(companyId, jobId, channel = 'DIRECT_LINK') {
        try {
            return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/share`, {
                method: 'POST',
                body: { channel }
            });
        } catch (error) {
            return null;
        }
    }
};
