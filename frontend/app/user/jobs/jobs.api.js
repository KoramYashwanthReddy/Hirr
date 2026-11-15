import { apiClient } from '../../../js/core/api-client.js';

export const jobsApi = {
    async searchJobs(query = '', location = '', page = 0, size = 50, filters = {}, options = {}) {
        const params = new URLSearchParams();
        if (typeof query === 'object' && query !== null) {
            const p = query;
            params.set('page', p.page !== undefined ? p.page : 0);
            params.set('size', p.size !== undefined ? p.size : size);
            if (p.query || p.q) params.set('q', p.query || p.q);
            if (p.location) params.set('location', p.location);
            if (p.locationId) params.set('locationId', p.locationId);
            if (p.categoryId) params.set('categoryId', p.categoryId);
            if (p.categorySlug) params.set('categorySlug', p.categorySlug);
            if (p.workplace && Array.isArray(p.workplace)) p.workplace.forEach(w => params.append('workplace', w));
            else if (p.workplace || p.workMode) params.set('workMode', p.workplace || p.workMode);
            const exp = p.experienceLevels || p.experienceLevel;
            if (Array.isArray(exp)) exp.forEach(e => params.append('experienceLevels', e));
            else if (exp) params.set('experienceLevel', exp);
            if (p.minExperience !== undefined) params.set('minExperience', p.minExperience);
            if (p.maxExperience !== undefined) params.set('maxExperience', p.maxExperience);
            if (p.educationLevel) params.set('educationLevel', p.educationLevel);
            const emp = p.employmentTypes || p.employmentType;
            if (Array.isArray(emp)) emp.forEach(et => params.append('employmentTypes', et));
            else if (emp) params.set('employmentType', emp);
            if (p.skills) params.set('skills', Array.isArray(p.skills) ? p.skills.join(',') : p.skills);
            if (p.skillIds) params.set('skillIds', Array.isArray(p.skillIds) ? p.skillIds.join(',') : p.skillIds);
            if (p.company) params.set('company', p.company);
            if (p.companyId) params.set('companyId', p.companyId);
            if (p.minSalary !== undefined || p.salaryMin !== undefined) params.set('minSalary', p.minSalary !== undefined ? p.minSalary : p.salaryMin);
            if (p.maxSalary !== undefined || p.salaryMax !== undefined) params.set('maxSalary', p.maxSalary !== undefined ? p.maxSalary : p.salaryMax);
            if (p.currency) params.set('currency', p.currency);
            if (p.payPeriod) params.set('payPeriod', p.payPeriod);
            if (p.postedWithin) params.set('postedWithin', p.postedWithin);
            if (p.sort || p.sortBy) params.set('sort', p.sort || p.sortBy);
            if (p.sortBy) params.set('sortBy', p.sortBy);
            if (p.sortDirection) params.set('sortDirection', p.sortDirection);
            if (p.under10Applicants) params.set('under10Applicants', 'true');
            if (p.easyApply) params.set('easyApply', 'true');
            if (p.isFeatured !== undefined) params.set('isFeatured', String(p.isFeatured));
            return await apiClient.request(`/api/v1/jobs?${params.toString()}`, { method: 'GET', signal: p.signal || options.signal });
        }

        params.set('page', page);
        params.set('size', size);
        if (query) params.set('q', query);
        if (location) params.set('location', location);
        if (filters && typeof filters === 'object') {
            if (filters.categoryId) params.set('categoryId', filters.categoryId);
            if (filters.locationId) params.set('locationId', filters.locationId);
            if (filters.workplace && Array.isArray(filters.workplace)) filters.workplace.forEach(w => params.append('workplace', w));
            else if (filters.workplace || filters.workMode) params.set('workMode', filters.workplace || filters.workMode);
            const exp = filters.experienceLevels || filters.experienceLevel;
            if (Array.isArray(exp)) exp.forEach(e => params.append('experienceLevels', e));
            else if (exp) params.set('experienceLevel', exp);
            if (filters.minExperience !== undefined) params.set('minExperience', filters.minExperience);
            if (filters.maxExperience !== undefined) params.set('maxExperience', filters.maxExperience);
            if (filters.educationLevel) params.set('educationLevel', filters.educationLevel);
            const emp = filters.employmentTypes || filters.employmentType;
            if (Array.isArray(emp)) emp.forEach(et => params.append('employmentTypes', et));
            else if (emp) params.set('employmentType', emp);
            if (filters.skills) params.set('skills', Array.isArray(filters.skills) ? filters.skills.join(',') : filters.skills);
            if (filters.company) params.set('company', filters.company);
            if (filters.minSalary !== undefined) params.set('minSalary', filters.minSalary);
            if (filters.maxSalary !== undefined) params.set('maxSalary', filters.maxSalary);
            if (filters.currency) params.set('currency', filters.currency);
            if (filters.payPeriod) params.set('payPeriod', filters.payPeriod);
            if (filters.postedWithin) params.set('postedWithin', filters.postedWithin);
            if (filters.sort || filters.sortBy) params.set('sort', filters.sort || filters.sortBy);
            if (filters.sortBy) params.set('sortBy', filters.sortBy);
            if (filters.sortDirection) params.set('sortDirection', filters.sortDirection);
            if (filters.under10Applicants) params.set('under10Applicants', 'true');
            if (filters.easyApply) params.set('easyApply', 'true');
            if (filters.isFeatured !== undefined) params.set('isFeatured', String(filters.isFeatured));
        }
        return await apiClient.request(`/api/v1/jobs?${params.toString()}`, { method: 'GET', signal: (filters && filters.signal) || options.signal });
    },
    async getSearchFilterSummary(companyId = null) {
        let url = '/api/v1/jobs/search/filters';
        if (companyId) url += `?companyId=${companyId}`;
        return await apiClient.request(url, { method: 'GET' });
    },
    async getSearchSuggestions(query = '', limit = 10) {
        return await apiClient.request(`/api/v1/jobs/search/suggestions?q=${encodeURIComponent(query)}&limit=${limit}`, { method: 'GET' });
    },
    async getJobById(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}`, { method: 'GET' });
    },
    async getVerificationEvidence(jobId) {
        return await apiClient.request(`/api/v1/jobs/${jobId}/verification-evidence`, { method: 'GET' });
    },
    async getJobStats() {
        return await apiClient.request('/api/jobs/stats', { method: 'GET' });
    },
    async applyForJob(jobId, applicationData = {}) {
        return await apiClient.request(`/api/jobs/${jobId}/apply`, {
            method: 'POST',
            body: applicationData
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
    async getRecommendedJobs(params = {}, legacySize = 20, options = {}) {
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
        return await apiClient.request(`/api/v1/recommendations/jobs?${queryParams.toString()}`, {
            method: 'GET',
            signal: (params && params.signal) || (options && options.signal)
        });
    },
    async getRecommendedJobDetail(jobId) {
        return await apiClient.request(`/api/v1/recommendations/jobs/${jobId}`, { method: 'GET' });
    },
    async submitJobRecommendationFeedback(jobId, feedbackType = 'RELEVANT', reason = null) {
        return await apiClient.request(`/api/v1/recommendations/jobs/${jobId}/feedback`, {
            method: 'POST',
            body: { feedbackType, reason }
        });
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

    async getJobCompatibility(jobId) {
        try {
            return await apiClient.request(`/api/jobs/${jobId}/match`, { method: 'GET' });
        } catch (e) {
            return await apiClient.request(`/api/v1/recommendations/match/jobs/${jobId}`, { method: 'GET' });
        }
    },
    async getJobSkillsGap(jobId) {
        try {
            return await apiClient.request(`/api/jobs/${jobId}/skills-gap`, { method: 'GET' });
        } catch (e) {
            return await apiClient.request(`/api/v1/recommendations/match/jobs/${jobId}/skills-gap`, { method: 'GET' });
        }
    },
    async saveJob(jobId) {
        return await this.starJob(jobId);
    },
    async unsaveJob(jobId) {
        return await this.unstarJob(jobId);
    },
    async getSavedJobs(page = 0, size = 20) {
        return await this.getStarredJobs(page, size);
    },
    async starJob(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}/star`, {
            method: 'PUT'
        });
    },
    async unstarJob(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}/star`, {
            method: 'DELETE'
        });
    },
    async getStarStatus(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}/star-status`, {
            method: 'GET'
        });
    },
    async getStarredJobs(page = 0, size = 20) {
        return await apiClient.request(`/api/users/me/starred-jobs?page=${page}&size=${size}`, {
            method: 'GET'
        });
    },
    async getJobCollections() {
        return await apiClient.request('/api/users/me/job-collections', {
            method: 'GET'
        });
    },
    async createJobCollection(data) {
        return await apiClient.request('/api/users/me/job-collections', {
            method: 'POST',
            body: data
        });
    },
    async getJobCollection(collectionId) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}`, {
            method: 'GET'
        });
    },
    async getJobCollectionJobs(collectionId, page = 0, size = 20) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}/jobs?page=${page}&size=${size}`, {
            method: 'GET'
        });
    },
    async updateJobCollection(collectionId, data) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}`, {
            method: 'PATCH',
            body: data
        });
    },
    async deleteJobCollection(collectionId) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}`, {
            method: 'DELETE'
        });
    },
    async addJobToCollection(collectionId, jobId) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}/jobs/${jobId}`, {
            method: 'PUT'
        });
    },
    async removeJobFromCollection(collectionId, jobId) {
        return await apiClient.request(`/api/users/me/job-collections/${collectionId}/jobs/${jobId}`, {
            method: 'DELETE'
        });
    },
    async submitJobFeedback(jobId, data) {
        return await apiClient.request(`/api/jobs/${jobId}/feedback`, {
            method: 'POST',
            body: data
        });
    },
    async getMyJobFeedback(jobId) {
        return await apiClient.request(`/api/jobs/${jobId}/feedback/my`, {
            method: 'GET'
        });
    },
    async evaluateJobAlert(id) {
        return await apiClient.request(`/api/users/me/job-alerts/${id}/evaluate`, {
            method: 'POST'
        });
    },
    async getFeatureCapabilities() {
        try {
            const res = await apiClient.request('/api/v1/jobs/features/capabilities', { method: 'GET' });
            return (res && res.data) ? res.data : (res || {});
        } catch (e) {
            // Fail-safe defaults: core search active, features degraded gracefully
            return {
                verificationBadges: true,
                explainableMatch: true,
                responseCommitments: true,
                enhancedFilters: true
            };
        }
    }
};
