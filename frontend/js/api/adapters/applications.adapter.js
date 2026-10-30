/**
 * HirrApp Job Applications Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 */

import { httpClient } from '../http-client.js';

export const applicationsAdapter = {
    /**
     * Submit application for a job.
     * Supports either JSON payload or multipart FormData (e.g. resume upload).
     */
    async applyForJob(jobId, applicationData) {
        if (typeof FormData !== 'undefined' && applicationData instanceof FormData) {
            return await httpClient.upload(`/api/jobs/${jobId}/apply`, applicationData);
        }
        return await httpClient.post(`/api/jobs/${jobId}/apply`, applicationData || {});
    },

    async getMyApplications() {
        return await httpClient.get('/api/applications');
    },

    async getApplicationById(applicationId) {
        return await httpClient.get(`/api/applications/${applicationId}`);
    },

    async getApplicationsForJob(jobId, page = 0, size = 50) {
        return await httpClient.get(`/api/jobs/${jobId}/applications`, {
            params: { page, size }
        });
    },

    async updateApplicationStatus(applicationId, status, notes = '') {
        return await httpClient.put(`/api/applications/${applicationId}/status`, {
            status,
            notes
        });
    }
};
