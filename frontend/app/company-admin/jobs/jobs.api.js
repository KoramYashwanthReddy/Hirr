import { apiClient } from '/js/core/api-client.js';

/**
 * Standardized Company Admin Jobs API Layer
 * Connects Company Admin workspace directly to canonical /api/company/{companyId}/jobs backend contracts.
 */
export const jobsApi = {

    async getActiveCompanyContext() {
        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            const list = res?.data || res || [];
            if (Array.isArray(list) && list.length > 0) {
                const active = list.find(m => m.status === 'ACTIVE') || list[0];
                return {
                    companyId: active.companyId || active.id || 1,
                    role: active.role || 'COMPANY_ADMIN',
                    companyName: active.companyName || 'Company Workspace'
                };
            }
        } catch (e) {
            console.warn('Failed to resolve active company context, using default', e);
        }
        return { companyId: 1, role: 'COMPANY_ADMIN', companyName: 'Company Workspace' };
    },

    async getActiveCompanyId() {
        const ctx = await this.getActiveCompanyContext();
        return ctx.companyId;
    },

    async getDashboardSummary() {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/dashboard-summary`, { method: 'GET' });
        return res?.data || res || {};
    },

    async getJobsMetrics() {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/stats`, { method: 'GET' });
        const data = res?.data || res || {};
        return {
            totalJobs: data.totalJobs || 0,
            totalJobsTrend: '↑ Active platform pipeline',
            activeJobs: data.activeJobs || 0,
            activeJobsTrend: 'Published & open',
            drafts: data.draftJobs || 0,
            draftsTrend: 'Unpublished drafts',
            pendingApproval: data.pendingApprovalJobs || 0,
            pendingTrend: 'Needs Review',
            closedJobs: data.closedJobs || 0,
            closedTrend: 'Archived positions',
            totalApplications: String(data.totalApplications || 0),
            totalApplicationsTrend: 'Talent submissions',
            quotaUsed: data.quotaUsed || 0,
            quotaLimit: data.quotaLimit || 0,
            quotaRemaining: data.quotaRemaining || 0,
            planName: data.planName || 'Company Enterprise'
        };
    },

    async getJobs(params = {}) {
        const companyId = await this.getActiveCompanyId();
        const cleanParams = {};
        Object.entries(params).forEach(([k, v]) => {
            if (v !== undefined && v !== null && v !== '' && v !== 'All') {
                cleanParams[k] = v;
            }
        });
        const query = new URLSearchParams(cleanParams).toString();
        const res = await apiClient.request(`/api/company/${companyId}/jobs${query ? '?' + query : ''}`, { method: 'GET' });
        
        const pageData = res?.data || res || {};
        const list = pageData.content || (Array.isArray(pageData) ? pageData : []);

        const mapped = list.map(j => {
            const statusUpper = (j.status || 'ACTIVE').toUpperCase();
            let statusClass = 'closed';
            let statusText = 'Closed';
            let progressPct = 100;
            let progressColor = '#64748B';

            if (statusUpper === 'ACTIVE' || statusUpper === 'PUBLISHED') {
                statusClass = 'active';
                statusText = 'Active hiring';
                progressPct = 70;
                progressColor = '#10B981';
            } else if (statusUpper === 'DRAFT') {
                statusClass = 'draft';
                statusText = 'Draft';
                progressPct = 20;
                progressColor = '#F59E0B';
            } else if (statusUpper === 'PENDING_APPROVAL' || statusUpper === 'PENDING') {
                statusClass = 'draft';
                statusText = 'Pending Approval';
                progressPct = 40;
                progressColor = '#EA580C';
            } else if (statusUpper === 'PAUSED') {
                statusClass = 'closed';
                statusText = 'Paused';
                progressPct = 50;
                progressColor = '#F59E0B';
            }

            const statusLabel = statusUpper.charAt(0) + statusUpper.slice(1).toLowerCase().replace('_', ' ');

            return {
                id: j.id,
                code: j.reqCode || `JOB-2026-${String(j.id).padStart(3, '0')}`,
                title: j.title || 'Untitled Role',
                department: j.department || 'General',
                type: j.employmentType || 'Full-time',
                mode: j.workMode || (j.location && j.location.toLowerCase().includes('remote') ? 'Remote' : 'On-site'),
                location: j.location || 'Remote',
                applications: j.applicationsCount || 0,
                deadline: j.applicationDeadline || 'Rolling',
                postedDate: j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently'),
                status: statusUpper,
                statusText: statusText,
                statusClass: statusClass,
                statusLabel: statusLabel,
                progressPct: progressPct,
                progressColor: progressColor,
                ownerAvatar: (j.postedBy || 'CA').substring(0, 2).toUpperCase(),
                ownerName: j.postedBy || 'Company Admin',
                ownerRole: 'Admin',
                assignedRecruiterId: j.assignedRecruiterId,
                assignedRecruiterName: j.assignedRecruiterName,
                assignedHiringManagerId: j.assignedHiringManagerId,
                assignedHiringManagerName: j.assignedHiringManagerName,
                version: j.version != null ? j.version : 0
            };
        });

        return {
            jobs: mapped,
            totalElements: pageData.totalElements != null ? pageData.totalElements : mapped.length,
            totalPages: pageData.totalPages != null ? pageData.totalPages : 1,
            currentPage: pageData.number != null ? pageData.number : 0,
            pageSize: pageData.size != null ? pageData.size : mapped.length
        };
    },

    async getJobDetails(jobId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, { method: 'GET' });
        return res?.data || res;
    },

    async duplicateJob(jobId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/duplicate`, { method: 'POST' });
        return res?.data || res;
    },

    async publishJob(jobId, version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/publish`, {
            method: 'POST',
            body: version != null ? { version } : {}
        });
        return res?.data || res;
    },

    async pauseJob(jobId, version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/pause`, {
            method: 'POST',
            body: version != null ? { version } : {}
        });
        return res?.data || res;
    },

    async resumeJob(jobId, version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/resume`, {
            method: 'POST',
            body: version != null ? { version } : {}
        });
        return res?.data || res;
    },

    async closeJob(jobId, reason = 'Position closed', version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/close`, {
            method: 'POST',
            body: { reason, version }
        });
        return res?.data || res;
    },

    async reopenJob(jobId, version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/reopen`, {
            method: 'POST',
            body: version != null ? { version } : {}
        });
        return res?.data || res;
    },

    async submitForApproval(jobId, notes = '', version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/submit-approval`, {
            method: 'POST',
            body: { notes, version }
        });
        return res?.data || res;
    },

    async approveJob(jobId, notes = 'Approved by Company Admin', version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/approve`, {
            method: 'POST',
            body: { notes, version }
        });
        return res?.data || res;
    },

    async rejectJob(jobId, reason = 'Requisition rejected', version = null) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/reject`, {
            method: 'POST',
            body: { reason, version }
        });
        return res?.data || res;
    },

    async assignRecruiter(jobId, userId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/assign-recruiter`, {
            method: 'POST',
            body: { userId }
        });
        return res?.data || res;
    },

    async assignHiringManager(jobId, userId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/assign-hiring-manager`, {
            method: 'POST',
            body: { userId }
        });
        return res?.data || res;
    },

    async deleteJob(jobId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}`, { method: 'DELETE' });
        return res?.data || res;
    },

    async getJobActivity(jobId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/company/${companyId}/jobs/${jobId}/activity`, { method: 'GET' });
        return res?.data || res || [];
    },

    /**
     * Module 19: Get screening questions for a job.
     */
    async getScreeningQuestions(jobId) {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions?companyId=${encodeURIComponent(companyId)}`);
        return res?.data || [];
    },

    /**
     * Module 19: Update screening questions for a job.
     */
    async updateScreeningQuestions(jobId, questions = []) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions?companyId=${encodeURIComponent(companyId)}`, {
            method: 'PUT',
            body: questions
        });
    },

    /**
     * Module 19: Delete screening questions for a job.
     */
    async deleteScreeningQuestions(jobId) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions?companyId=${encodeURIComponent(companyId)}`, {
            method: 'DELETE'
        });
    },

    /**
     * Module 19: Get screening templates.
     */
    async getScreeningTemplates() {
        const companyId = await this.getActiveCompanyId();
        const res = await apiClient.request(`/api/v1/jobs/manage/screening-templates?companyId=${encodeURIComponent(companyId)}`);
        return res?.data || [];
    },

    /**
     * Module 19: Apply a screening template to a job.
     */
    async applyScreeningTemplate(jobId, templateId) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions/from-template?templateId=${encodeURIComponent(templateId)}&companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST'
        });
    },

    /**
     * Module 06 / Module 17: Get authoritative job posting entitlements and quota usage
     */
    async getJobEntitlements() {
        const companyId = await this.getActiveCompanyId();
        try {
            return await apiClient.request(`/api/v1/jobs/manage/entitlements?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Module 06 / Module 17: Preflight validate a proposed job operation
     */
    async preflightJobOperation(operation, jobId = null) {
        const companyId = await this.getActiveCompanyId();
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
    async getPromotionEligibility(jobId) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions/eligibility?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },

    /**
     * Module 06 / Module 18: Activate or schedule a job promotion
     */
    async promoteJob(jobId, payload) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Module 06 / Module 18: List promotion history for a job
     */
    async listJobPromotions(jobId) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions?companyId=${encodeURIComponent(companyId)}`, { method: 'GET' });
    },

    /**
     * Module 06 / Module 18: Cancel an active or scheduled job promotion
     */
    async cancelJobPromotion(jobId, promotionId, reason = '') {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/promotions/${promotionId}/cancel?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            body: { reason }
        });
    },

    /**
     * Module 69: Preview Featured Job / Recruitment Feature credit consumption
     */
    async previewRecruitmentFeatureCreditRedemption(jobId, operationType = 'FEATURED_JOB_LISTING', options = {}) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request('/api/v1/credit-recruitment-features/preview', {
            method: 'POST',
            body: {
                companyId,
                targetJobId: jobId,
                operationType,
                ...options
            }
        });
    },

    /**
     * Module 69: Execute Featured Job / Recruitment Feature credit redemption
     */
    async redeemRecruitmentFeatureWithCredits(jobId, operationType = 'FEATURED_JOB_LISTING', idempotencyKey, options = {}) {
        const companyId = await this.getActiveCompanyId();
        return await apiClient.request('/api/v1/credit-recruitment-features/redeem', {
            method: 'POST',
            body: {
                companyId,
                targetJobId: jobId,
                operationType,
                idempotencyKey: idempotencyKey || `rfcred_${companyId}_${jobId}_${Date.now()}`,
                ...options
            }
        });
    }
};
