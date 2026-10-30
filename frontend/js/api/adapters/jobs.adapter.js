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
                page: params.page !== undefined ? params.page : 0,
                size: params.size !== undefined ? params.size : 20,
                q: params.q || params.query || '',
                location: params.location || '',
                locationId: params.locationId || undefined,
                categoryId: params.categoryId || undefined,
                categorySlug: params.categorySlug || undefined,
                workMode: params.workMode || params.workplace || '',
                workplace: params.workplace || undefined,
                experienceLevel: params.experienceLevel || '',
                minExperience: params.minExperience !== undefined ? params.minExperience : undefined,
                maxExperience: params.maxExperience !== undefined ? params.maxExperience : undefined,
                educationLevel: params.educationLevel || undefined,
                employmentType: params.employmentType || '',
                skills: Array.isArray(params.skills) ? params.skills.join(',') : (params.skills || undefined),
                skillIds: Array.isArray(params.skillIds) ? params.skillIds.join(',') : (params.skillIds || undefined),
                company: params.company || undefined,
                companyId: params.companyId || undefined,
                minSalary: params.minSalary !== undefined ? params.minSalary : params.salaryMin,
                maxSalary: params.maxSalary !== undefined ? params.maxSalary : params.salaryMax,
                salaryMin: params.salaryMin !== undefined ? params.salaryMin : params.minSalary,
                salaryMax: params.salaryMax !== undefined ? params.salaryMax : params.maxSalary,
                currency: params.currency || undefined,
                payPeriod: params.payPeriod || undefined,
                postedWithin: params.postedWithin || undefined,
                status: params.status || undefined,
                easyApply: params.easyApply !== undefined ? params.easyApply : undefined,
                under10Applicants: params.under10Applicants !== undefined ? params.under10Applicants : undefined,
                isFeatured: params.isFeatured !== undefined ? params.isFeatured : undefined,
                sort: params.sort || params.sortBy || '',
                sortBy: params.sortBy || undefined,
                sortDirection: params.sortDirection || undefined
            };

            // Strip undefined and empty string keys (except page=0)
            Object.keys(queryParams).forEach(key => {
                if (queryParams[key] === undefined || (typeof queryParams[key] === 'string' && queryParams[key].trim() === '' && key !== 'q')) {
                    delete queryParams[key];
                }
            });
        }

        try {
            return await httpClient.get('/api/v1/jobs', { params: queryParams });
        } catch (err) {
            // Fallback to legacy route if canonical search endpoint is unavailable
            if (err.status === 404) {
                return await httpClient.get('/api/jobs/search', { params: queryParams });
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
    },

    // -------------------------------------------------------------
    // Centralized Job Management (Module 04)
    // -------------------------------------------------------------

    /**
     * Create a job via canonical management service.
     * Route: POST /api/v1/jobs/manage
     */
    async createJob(jobData) {
        return await httpClient.post('/api/v1/jobs/manage', jobData);
    },

    /**
     * Update an existing job requisition with optimistic locking version support.
     * Route: PUT /api/v1/jobs/manage/{jobId}
     */
    async updateJob(jobId, jobData, options = {}) {
        const headers = {};
        const v = options.version != null ? options.version : (jobData ? jobData.version : null);
        if (v != null) {
            headers['If-Match'] = `"${v}"`;
        }
        return await httpClient.put(`/api/v1/jobs/manage/${jobId}`, jobData, { headers });
    },

    /**
     * Retrieve job details for editing with version token.
     * Route: GET /api/v1/jobs/manage/{jobId}
     */
    async getJobForEdit(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get(`/api/v1/jobs/manage/${jobId}`, { params });
    },

    /**
     * Transition job status (DRAFT, PUBLISHED, PAUSED, CLOSED, ARCHIVED).
     * Route: PATCH /api/v1/jobs/manage/{jobId}/status?status={status}
     */
    async updateJobStatus(jobId, status) {
        return await httpClient.patch(`/api/v1/jobs/manage/${jobId}/status`, null, {
            params: { status }
        });
    },

    /**
     * Delete or soft-archive job requisition.
     * Route: DELETE /api/v1/jobs/manage/{jobId}
     */
    async deleteJob(jobId) {
        return await httpClient.delete(`/api/v1/jobs/manage/${jobId}`);
    },

    /**
     * Duplicate an existing job requisition as a new DRAFT.
     * Route: POST /api/v1/jobs/manage/{jobId}/duplicate
     */
    async duplicateJob(jobId, options = {}) {
        const params = options.companyId ? { companyId: options.companyId } : {};
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/duplicate`, null, { params });
    },

    /**
     * Retrieve authenticated individual poster's jobs.
     * Route: GET /api/v1/jobs/manage/mine
     */
    async getMyIndividualJobs(page = 0, size = 20) {
        return await httpClient.get('/api/v1/jobs/manage/mine', {
            params: { page, size }
        });
    },

    /**
     * Retrieve company job requisitions for company admin or recruiter.
     * Route: GET /api/v1/jobs/manage/company/{companyId}
     */
    async getCompanyManagementJobs(companyId, page = 0, size = 20) {
        return await httpClient.get(`/api/v1/jobs/manage/company/${companyId}`, {
            params: { page, size }
        });
    },

    /**
     * Retrieve job management dashboard statistics.
     * Route: GET /api/v1/jobs/manage/stats
     */
    async getJobManagementStats(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/jobs/manage/stats', { params });
    },

    // -------------------------------------------------------------
    // Dynamic Job Creation & Draft Management (Module 05)
    // -------------------------------------------------------------

    /**
     * Save an incomplete or work-in-progress requisition as a draft.
     * Route: POST /api/v1/jobs/manage/draft
     */
    async saveDraft(draftData) {
        return await httpClient.post('/api/v1/jobs/manage/draft', draftData);
    },

    /**
     * Update an existing draft requisition with optimistic locking version support.
     * Route: PUT /api/v1/jobs/manage/draft/{draftId}
     */
    async updateDraft(draftId, draftData, options = {}) {
        const headers = {};
        const v = options.version != null ? options.version : (draftData ? draftData.version : null);
        if (v != null) {
            headers['If-Match'] = `"${v}"`;
        }
        return await httpClient.put(`/api/v1/jobs/manage/draft/${draftId}`, draftData, { headers });
    },

    /**
     * Retrieve drafts owned by individual or tenant company.
     * Route: GET /api/v1/jobs/manage/drafts
     */
    async getDrafts(companyId = null, page = 0, size = 20) {
        const params = { page, size };
        if (companyId) params.companyId = companyId;
        return await httpClient.get('/api/v1/jobs/manage/drafts', { params });
    },

    /**
     * Publish a draft or existing requisition after validating all required sections.
     * Route: POST /api/v1/jobs/manage/{jobId}/publish
     */
    async publishJob(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/publish`, null, { params });
    },

    /**
     * Retrieve the canonical dynamic job creation form metadata configuration.
     * Route: GET /api/v1/jobs/manage/form-config
     */
    async getJobFormConfig() {
        return await httpClient.get('/api/v1/jobs/manage/form-config');
    },

    // -------------------------------------------------------------
    // Job Lifecycle, Scheduling & Expiration (Module 07)
    // -------------------------------------------------------------

    /**
     * Schedule a job for future publication.
     * Route: POST /api/v1/jobs/manage/{jobId}/schedule
     */
    async scheduleJob(jobId, scheduledPublishAt, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/schedule`, {
            scheduledPublishAt,
            version
        }, { headers });
    },

    /**
     * Cancel scheduled publication, reverting back to DRAFT.
     * Route: POST /api/v1/jobs/manage/{jobId}/cancel-schedule
     */
    async cancelScheduledJob(jobId, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/cancel-schedule`, null, { headers });
    },

    /**
     * Submit draft requisition for review and approval.
     * Route: POST /api/v1/jobs/manage/{jobId}/submit-approval
     */
    async submitForApproval(jobId, notes = '', version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/submit-approval`, {
            notes,
            version
        }, { headers });
    },

    /**
     * Authoritative approval of pending requisition.
     * Route: POST /api/v1/jobs/manage/{jobId}/approve
     */
    async approveJob(jobId, notes = '', version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/approve`, {
            notes,
            version
        }, { headers });
    },

    /**
     * Reject pending requisition with reason.
     * Route: POST /api/v1/jobs/manage/{jobId}/reject
     */
    async rejectJob(jobId, reason = '', version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/reject`, {
            reason,
            version
        }, { headers });
    },

    /**
     * Pause active requisition listing.
     * Route: POST /api/v1/jobs/manage/{jobId}/pause
     */
    async pauseJob(jobId, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/pause`, null, { headers });
    },

    /**
     * Resume paused requisition back to active listing.
     * Route: POST /api/v1/jobs/manage/{jobId}/resume
     */
    async resumeJob(jobId, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/resume`, null, { headers });
    },

    /**
     * Close requisition with reason.
     * Route: POST /api/v1/jobs/manage/{jobId}/close
     */
    async closeJob(jobId, reason = '', version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/close`, {
            reason,
            version
        }, { headers });
    },

    /**
     * Reopen closed or expired requisition.
     * Route: POST /api/v1/jobs/manage/{jobId}/reopen
     */
    async reopenJob(jobId, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/reopen`, null, { headers });
    },

    /**
     * Archive requisition.
     * Route: POST /api/v1/jobs/manage/{jobId}/archive
     */
    async archiveJob(jobId, version = null) {
        const headers = {};
        if (version != null) {
            headers['If-Match'] = `"${version}"`;
        }
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/archive`, {
            version
        }, { headers });
    },

    /**
     * Module 17: Retrieve authoritative job posting entitlements and quota usage.
     * Route: GET /api/v1/jobs/manage/entitlements
     */
    async getJobEntitlements(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/jobs/manage/entitlements', { params });
    },

    /**
     * Module 17: Preflight validate a proposed job lifecycle operation.
     * Route: GET /api/v1/jobs/manage/entitlements/preflight
     */
    async preflightJobOperation(operation, companyId = null, jobId = null) {
        const params = { operation };
        if (companyId) params.companyId = companyId;
        if (jobId) params.jobId = jobId;
        return await httpClient.get('/api/v1/jobs/manage/entitlements/preflight', { params });
    },

    /**
     * Module 18: Check promotion eligibility for a job.
     * Route: GET /api/v1/jobs/manage/{jobId}/promotions/eligibility
     */
    async getPromotionEligibility(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get(`/api/v1/jobs/manage/${jobId}/promotions/eligibility`, { params });
    },

    /**
     * Module 18: Activate or schedule a job promotion.
     * Route: POST /api/v1/jobs/manage/{jobId}/promotions
     */
    async promoteJob(jobId, payload = {}, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/promotions`, payload, { params });
    },

    /**
     * Module 18: List promotion history for a job.
     * Route: GET /api/v1/jobs/manage/{jobId}/promotions
     */
    async listJobPromotions(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get(`/api/v1/jobs/manage/${jobId}/promotions`, { params });
    },

    /**
     * Module 18: Get a specific job promotion by ID.
     * Route: GET /api/v1/jobs/manage/{jobId}/promotions/{promotionId}
     */
    async getJobPromotion(jobId, promotionId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get(`/api/v1/jobs/manage/${jobId}/promotions/${promotionId}`, { params });
    },

    /**
     * Module 18: Cancel an active or scheduled job promotion.
     * Route: POST /api/v1/jobs/manage/{jobId}/promotions/{promotionId}/cancel
     */
    async cancelJobPromotion(jobId, promotionId, reason = '', companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/promotions/${promotionId}/cancel`, { reason }, { params });
    },

    // -------------------------------------------------------------
    // Module 19: Structured Job Content, Compensation & Screening Questions
    // -------------------------------------------------------------

    /**
     * Retrieve screening questions for a job requisition.
     * Route: GET /api/v1/jobs/manage/{jobId}/screening-questions
     */
    async getJobScreeningQuestions(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get(`/api/v1/jobs/manage/${jobId}/screening-questions`, { params });
    },

    /**
     * Update/configure screening questions for a job requisition.
     * Route: PUT /api/v1/jobs/manage/{jobId}/screening-questions
     */
    async updateJobScreeningQuestions(jobId, questions = [], companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.put(`/api/v1/jobs/manage/${jobId}/screening-questions`, questions, { params });
    },

    /**
     * Delete/clear all screening questions from a job requisition.
     * Route: DELETE /api/v1/jobs/manage/{jobId}/screening-questions
     */
    async deleteJobScreeningQuestions(jobId, companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.delete(`/api/v1/jobs/manage/${jobId}/screening-questions`, { params });
    },

    /**
     * Retrieve available company/system screening templates.
     * Route: GET /api/v1/jobs/manage/screening-templates
     */
    async getScreeningTemplates(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/jobs/manage/screening-templates', { params });
    },

    /**
     * Apply a pre-configured screening template to a job requisition.
     * Route: POST /api/v1/jobs/manage/{jobId}/screening-questions/from-template
     */
    async applyScreeningTemplate(jobId, templateId, companyId = null) {
        const params = { templateId };
        if (companyId) params.companyId = companyId;
        return await httpClient.post(`/api/v1/jobs/manage/${jobId}/screening-questions/from-template`, null, { params });
    },

    // -------------------------------------------------------------
    // MODULE 20 — JOB CATEGORIES, SKILLS TAXONOMY & CLASSIFICATION
    // -------------------------------------------------------------

    /**
     * Retrieve complete reference data bundle for job creation and search filters.
     * Route: GET /api/v1/reference-data/bundle
     */
    async getReferenceDataBundle() {
        return await httpClient.get('/api/v1/reference-data/bundle');
    },

    /**
     * Retrieve hierarchical or flat job categories.
     * Route: GET /api/v1/reference-data/categories
     */
    async getJobCategories(tree = true) {
        return await httpClient.get('/api/v1/reference-data/categories', { params: { tree } });
    },

    /**
     * Search job categories by prefix or keyword.
     * Route: GET /api/v1/reference-data/categories/search
     */
    async searchJobCategories(query) {
        return await httpClient.get('/api/v1/reference-data/categories/search', { params: { q: query } });
    },

    /**
     * Search canonical skills and aliases with autocomplete support.
     * Route: GET /api/v1/reference-data/skills/search
     */
    async searchSkills(query, limit = 15) {
        return await httpClient.get('/api/v1/reference-data/skills/search', { params: { q: query, limit } });
    },

    /**
     * Retrieve popular canonical skills.
     * Route: GET /api/v1/reference-data/skills/popular
     */
    async getPopularSkills(limit = 30) {
        return await httpClient.get('/api/v1/reference-data/skills/popular', { params: { limit } });
    },

    /**
     * Resolve a skill query or alias to canonical name and id.
     * Route: GET /api/v1/reference-data/skills/resolve
     */
    async resolveSkill(name) {
        return await httpClient.get('/api/v1/reference-data/skills/resolve', { params: { name } });
    },

    /**
     * Search structured locations with hierarchy context.
     * Route: GET /api/v1/reference-data/locations/search
     */
    async searchLocations(query, limit = 15) {
        return await httpClient.get('/api/v1/reference-data/locations/search', { params: { q: query, limit } });
    },

    /**
     * Retrieve structured location hierarchy tree.
     * Route: GET /api/v1/reference-data/locations/hierarchy
     */
    async getLocationHierarchy() {
        return await httpClient.get('/api/v1/reference-data/locations/hierarchy');
    },

    /**
     * Retrieve canonical employment types.
     * Route: GET /api/v1/reference-data/employment-types
     */
    async getEmploymentTypes() {
        return await httpClient.get('/api/v1/reference-data/employment-types');
    },

    /**
     * Retrieve canonical workplace arrangements.
     * Route: GET /api/v1/reference-data/workplace-arrangements
     */
    async getWorkplaceArrangements() {
        return await httpClient.get('/api/v1/reference-data/workplace-arrangements');
    },

    /**
     * Retrieve canonical experience levels.
     * Route: GET /api/v1/reference-data/experience-levels
     */
    async getExperienceLevels() {
        return await httpClient.get('/api/v1/reference-data/experience-levels');
    },

    /**
     * Retrieve canonical education levels.
     * Route: GET /api/v1/reference-data/education-levels
     */
    async getEducationLevels() {
        return await httpClient.get('/api/v1/reference-data/education-levels');
    },

    // -------------------------------------------------------------
    // Individual Job Poster Eligibility & Verification (Module 09/34)
    // -------------------------------------------------------------

    /**
     * Retrieve authenticated individual poster eligibility and verification status.
     * Route: GET /api/v1/jobs/poster/eligibility
     */
    async getPosterEligibility() {
        return await httpClient.get('/api/v1/jobs/poster/eligibility');
    },

    /**
     * Submit individual poster verification request.
     * Route: POST /api/v1/jobs/poster/verify
     */
    async submitPosterVerification(request) {
        return await httpClient.post('/api/v1/jobs/poster/verify', request);
    },

    /**
     * Retrieve existing individual poster verification application details.
     * Route: GET /api/v1/jobs/poster/verification
     */
    async getPosterVerification() {
        return await httpClient.get('/api/v1/jobs/poster/verification');
    }
};


