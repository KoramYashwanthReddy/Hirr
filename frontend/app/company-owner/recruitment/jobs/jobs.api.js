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
     * Get active company context
     */
    async getActiveCompanyContext() {
        try {
            return await apiClient.request('/api/company/active-context', { method: 'GET' });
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
     * Publish job posting
     */
    async publishJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/publish`, {
            method: 'POST'
        });
    },

    /**
     * Pause job posting
     */
    async pauseJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/pause`, {
            method: 'POST'
        });
    },

    /**
     * Close job posting
     */
    async closeJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/close`, {
            method: 'POST'
        });
    },

    /**
     * Duplicate job posting into a new draft
     */
    async duplicateJob(companyId, jobId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/duplicate`, {
            method: 'POST'
        });
    },

    /**
     * Assign Recruiter to job posting
     */
    async assignRecruiter(companyId, jobId, recruiterUserId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/assign-recruiter`, {
            method: 'POST',
            body: { userId: recruiterUserId }
        });
    },

    /**
     * Assign Hiring Manager to job posting
     */
    async assignHiringManager(companyId, jobId, hiringManagerUserId) {
        return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/assign-hiring-manager`, {
            method: 'POST',
            body: { userId: hiringManagerUserId }
        });
    },

    /**
     * Get rich recruitment dashboard summary
     */
    async getDashboardSummary(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/jobs/dashboard-summary`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Get job activity history
     */
    async getJobActivity(companyId, jobId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/activity`, { method: 'GET' });
        } catch (error) {
            return [];
        }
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
    },

    /**
     * Get company workspace usage limits and active quotas (Module 34)
     */
    async getWorkspaceUsage(companyId) {
        try {
            return await apiClient.request(`/api/v1/workspace/usage?companyId=${companyId}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Evaluate specific feature entitlement and remaining quota (Module 34)
     */
    async evaluateFeatureQuota(companyId, featureCode) {
        try {
            return await apiClient.request(`/api/v1/workspace/usage/${featureCode}?companyId=${companyId}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Module 06 / Module 17: Get authoritative job posting entitlements and quota usage
     */
    async getJobEntitlements(companyId) {
        try {
            return await apiClient.request(`/api/v1/jobs/manage/entitlements?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Module 06 / Module 17: Preflight validate a proposed job operation
     */
    async preflightJobOperation(companyId, operation, jobId = null) {
        try {
            const params = new URLSearchParams({ operation, companyId });
            if (jobId) params.append('jobId', jobId);
            return await apiClient.request(`/api/v1/jobs/manage/entitlements/preflight?${params.toString()}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Module 06 / Module 18: Check promotion eligibility for a job
     */
    async getPromotionEligibility(companyId, jobId) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions/eligibility?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },

    /**
     * Module 06 / Module 18: Activate or schedule a job promotion
     */
    async promoteJob(companyId, jobId, payload) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Module 06 / Module 18: List promotion history for a job
     */
    async listJobPromotions(companyId, jobId) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },

    /**
     * Module 06 / Module 18: Cancel an active or scheduled job promotion
     */
    async cancelJobPromotion(companyId, jobId, promotionId, reason = '') {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions/${promotionId}/cancel?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: { reason }
        });
    },

    /**
     * Dynamic Job Form Engine API methods (Module 43)
     */
    async getJobForm(companyId, formId) {
        return await apiClient.request(`/api/company/${companyId}/forms/${formId}`, { method: 'GET' });
    },

    async getJobFormForJob(companyId, jobId) {
        return await apiClient.request(`/api/jobs/${jobId}/application-form`, { method: 'GET' });
    },

    async createJobForm(companyId, jobId, formData) {
        const url = jobId ? `/api/company/${companyId}/forms?jobId=${jobId}` : `/api/company/${companyId}/forms`;
        return await apiClient.request(url, {
            method: 'POST',
            body: formData
        });
    },

    async updateDraftForm(companyId, formId, fields) {
        return await apiClient.request(`/api/company/${companyId}/forms/${formId}`, {
            method: 'PUT',
            body: fields
        });
    },

    async publishJobForm(companyId, formId) {
        return await apiClient.request(`/api/company/${companyId}/forms/${formId}/publish`, {
            method: 'POST'
        });
    },

    async getFormVersions(companyId, formId) {
        return await apiClient.request(`/api/company/${companyId}/forms/${formId}/versions`, { method: 'GET' });
    },

    async getAvailableFormTemplates(companyId) {
        return await apiClient.request(`/api/company/${companyId}/forms/templates`, { method: 'GET' });
    },

    async createFormFromTemplate(companyId, jobId, templateId, formName) {
        const params = new URLSearchParams();
        if (jobId) params.append('jobId', jobId);
        params.append('templateId', templateId);
        if (formName) params.append('formName', formName);
        return await apiClient.request(`/api/company/${companyId}/forms/from-template?${params.toString()}`, {
            method: 'POST'
        });
    },

    /**
     * Module 69: List eligible recruitment credit features for company/job/campaign
     */
    async getEligibleRecruitmentCreditFeatures(companyId, targetJobId = null, targetCampaignId = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (targetJobId) params.append('targetJobId', targetJobId);
        if (targetCampaignId) params.append('targetCampaignId', targetCampaignId);
        return await apiClient.request(`/api/v1/credit-recruitment-features/eligible?${params.toString()}`, { method: 'GET' });
    },

    /**
     * Module 69: Preview a Featured Job Listing, Job Promotion, or Campaign Boost credit redemption
     */
    async previewRecruitmentFeatureCreditRedemption(payload) {
        return await apiClient.request('/api/v1/credit-recruitment-features/preview', {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Module 69: Redeem Hirr Credits (or included entitlement) to activate/extend a Featured Job or Campaign Boost
     */
    async redeemRecruitmentFeatureWithCredits(payload) {
        return await apiClient.request('/api/v1/credit-recruitment-features/redeem', {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Module 69: List recruitment feature credit redemptions for a company or job
     */
    async listRecruitmentFeatureRedemptions(companyId, targetJobId = null, page = 0, size = 20) {
        const params = new URLSearchParams({ page, size });
        if (companyId) params.append('companyId', companyId);
        if (targetJobId) params.append('targetJobId', targetJobId);
        return await apiClient.request(`/api/v1/credit-recruitment-features/redemptions?${params.toString()}`, { method: 'GET' });
    }
};
