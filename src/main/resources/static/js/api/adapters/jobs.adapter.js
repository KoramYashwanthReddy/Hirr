/**
 * HirrApp Jobs & Dynamic Job Form Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Implements:
 * - Canonical (/api/v1/jobs) & legacy fallback job search
 * - Job details, alerts, preferences
 * - Dynamic Job Form Engine (Candidate schemas & Recruiter schema authoring)
 */

import { httpClient } from '../http-client.js';

export const jobsAdapter = {
    /**
     * Search jobs using canonical /api/v1/jobs with full parameter normalization
     */
    async searchJobs(params = {}) {
        let queryParams = {};
        if (typeof params === 'string') {
            queryParams = { q: params };
        } else if (typeof params === 'object' && params !== null) {
            queryParams = {
                page: params.page || 0,
                size: params.size || 20,
                q: params.q || params.query || '',
                location: params.location || '',
                workMode: params.workMode || params.workplace || '',
                experienceLevel: params.experienceLevel || '',
                employmentType: params.employmentType || '',
                sort: params.sort || ''
            };
        }

        try {
            return await httpClient.get('/api/v1/jobs', { params: queryParams });
        } catch (err) {
            // Fallback to legacy route if canonical search endpoint is unavailable
            if (err.status === 404) {
                return await httpClient.get('/api/jobs', { params: queryParams });
            }
            throw err;
        }
    },

    async getJobById(jobId) {
        try {
            return await httpClient.get(`/api/v1/jobs/${jobId}`);
        } catch (err) {
            if (err.status === 404) {
                return await httpClient.get(`/api/jobs/${jobId}`);
            }
            throw err;
        }
    },

    async getSearchFilterSummary(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/jobs/search/filters', { params });
    },

    async getSearchSuggestions(query = '', limit = 10) {
        return await httpClient.get('/api/v1/jobs/search/suggestions', {
            params: { q: query, limit }
        });
    },

    async getJobPreferences() {
        return await httpClient.get('/api/users/me/job-preferences');
    },

    async saveJobPreferences(data) {
        return await httpClient.put('/api/users/me/job-preferences', data);
    },

    async deleteJobPreferences() {
        return await httpClient.delete('/api/users/me/job-preferences');
    },

    async getJobAlerts() {
        return await httpClient.get('/api/users/me/job-alerts');
    },

    async createJobAlert(data) {
        return await httpClient.post('/api/users/me/job-alerts', data);
    },

    async updateJobAlert(id, data) {
        return await httpClient.put(`/api/users/me/job-alerts/${id}`, data);
    },

    async deleteJobAlert(id) {
        return await httpClient.delete(`/api/users/me/job-alerts/${id}`);
    },

    async getRecommendedJobs(params = {}) {
        return await httpClient.get('/api/v1/recommendations/jobs', { params });
    },

    async saveJob(jobId) {
        return await httpClient.post(`/api/v1/recommendations/jobs/${jobId}/save`);
    },

    async unsaveJob(jobId) {
        return await httpClient.delete(`/api/v1/recommendations/jobs/${jobId}/save`);
    },

    async getSavedJobs(page = 0, size = 20) {
        return await httpClient.get('/api/v1/recommendations/jobs/saved', { params: { page, size } });
    },

    // -------------------------------------------------------------
    // Dynamic Job Form Engine (Candidate & Public)
    // -------------------------------------------------------------

    /**
     * Retrieves published application form schema for a specific job.
     * Route: GET /api/jobs/{jobId}/application-form
     */
    async getPublishedFormForJob(jobId) {
        return await httpClient.get(`/api/jobs/${jobId}/application-form`);
    },

    /**
     * Validates candidate answers against published schema.
     * Route: POST /api/jobs/{jobId}/application-form/validate
     */
    async validateJobFormSubmission(jobId, formVersionId, answers = {}) {
        return await httpClient.post(`/api/jobs/${jobId}/application-form/validate`, {
            formVersionId,
            answers
        });
    },

    // -------------------------------------------------------------
    // Dynamic Job Form Engine (Recruiter & Company Owner)
    // -------------------------------------------------------------

    /**
     * Create an application form schema for a job or template.
     * Route: POST /api/company/{companyId}/forms
     */
    async createJobForm(companyId, formDto, jobId = null) {
        const params = jobId ? { jobId } : {};
        return await httpClient.post(`/api/company/${companyId}/forms`, formDto, { params });
    },

    /**
     * Retrieve a specific job application form.
     * Route: GET /api/company/{companyId}/forms/{formId}
     */
    async getJobForm(companyId, formId) {
        return await httpClient.get(`/api/company/${companyId}/forms/${formId}`);
    },

    /**
     * Update draft schema fields.
     * Route: PUT /api/company/{companyId}/forms/{formId}
     */
    async updateDraftJobForm(companyId, formId, fields = []) {
        return await httpClient.put(`/api/company/${companyId}/forms/${formId}`, fields);
    },

    /**
     * Publish a draft schema version for production usage.
     * Route: POST /api/company/{companyId}/forms/{formId}/publish
     */
    async publishJobForm(companyId, formId, changeSummary = 'Published updated version') {
        return await httpClient.post(`/api/company/${companyId}/forms/${formId}/publish`, {
            changeSummary
        });
    }
};
