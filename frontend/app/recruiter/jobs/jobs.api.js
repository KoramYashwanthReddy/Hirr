import { apiClient } from '/js/core/api-client.js';

/**
 * Standardized Recruiter Jobs API Client
 * Interacts with authoritative backend /api/recruiter/* endpoints.
 */
export const jobsApi = {
    /**
     * Retrieve recruiter-scoped dashboard statistics including assigned metrics.
     */
    async getDashboard() {
        try {
            const res = await apiClient.request('/api/recruiter/dashboard');
            return res?.data || {
                totalJobs: 0,
                activeJobs: 0,
                assignedJobs: 0,
                activeAssignedJobs: 0,
                draftJobs: 0,
                pendingApprovalJobs: 0,
                pausedJobs: 0,
                closedJobs: 0,
                totalApplications: 0,
                scheduledInterviews: 0
            };
        } catch (e) {
            console.error('Failed to load recruiter dashboard stats:', e);
            return {
                totalJobs: 0,
                activeJobs: 0,
                assignedJobs: 0,
                activeAssignedJobs: 0,
                draftJobs: 0,
                pendingApprovalJobs: 0,
                pausedJobs: 0,
                closedJobs: 0,
                totalApplications: 0,
                scheduledInterviews: 0
            };
        }
    },

    /**
     * Retrieve paginated recruiter jobs supporting keyword search, status, department, location,
     * and assignedOnly filtering.
     */
    async getJobs(params = {}) {
        const cleanParams = {};
        for (const [key, val] of Object.entries(params)) {
            if (val !== undefined && val !== null && val !== '') {
                cleanParams[key] = val;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        const res = await apiClient.request(`/api/recruiter/jobs${query ? '?' + query : ''}`);
        
        let content = [];
        let totalElements = 0;
        let totalPages = 1;
        let page = 0;

        if (res?.data?.content && Array.isArray(res.data.content)) {
            content = res.data.content;
            totalElements = res.data.totalElements || content.length;
            totalPages = res.data.totalPages || 1;
            page = res.data.page || 0;
        } else if (res?.data && Array.isArray(res.data)) {
            content = res.data;
            totalElements = content.length;
        } else if (Array.isArray(res)) {
            content = res;
            totalElements = content.length;
        }

        const items = content.map(j => ({
            id: j.id != null ? String(j.id) : (j.reqCode || 'JOB-N/A'),
            rawId: j.id,
            reqCode: j.reqCode || (j.id ? `REQ-2026-${String(j.id).padStart(3, '0')}` : 'REQ-DRAFT'),
            title: j.title || 'Untitled Role',
            dept: j.department || 'General',
            location: j.location || 'Remote',
            type: j.employmentType || 'Full-time',
            workMode: j.workMode || 'On-site',
            apps: j.applicationsCount != null ? j.applicationsCount : 0,
            views: j.viewsCount != null ? j.viewsCount : 0,
            openings: j.openingsCount != null ? j.openingsCount : 1,
            assignedRecruiterId: j.assignedRecruiterId,
            assignedRecruiterName: j.assignedRecruiterName || 'Unassigned',
            assignedHiringManagerId: j.assignedHiringManagerId,
            assignedHiringManagerName: j.assignedHiringManagerName || 'Unassigned',
            status: j.status ? (j.status.charAt(0).toUpperCase() + j.status.slice(1).toLowerCase()) : 'Active',
            rawStatus: (j.status || 'ACTIVE').toUpperCase(),
            created: j.createdOnFormatted || (j.createdAt ? String(j.createdAt).split('T')[0] : 'Recently'),
            version: j.version || 1
        }));

        return {
            items,
            totalElements,
            totalPages,
            page
        };
    },

    /**
     * Retrieve single job detail by ID.
     */
    async getJobDetails(id) {
        const res = await apiClient.request(`/api/recruiter/jobs/${id}`);
        return res?.data || res;
    },

    /**
     * Create new job requisition or draft.
     */
    async createJob(jobData) {
        return await apiClient.request('/api/recruiter/jobs', {
            method: 'POST',
            body: jobData
        });
    },

    /**
     * Duplicate job into new draft.
     */
    async duplicateJob(id) {
        return await apiClient.request(`/api/recruiter/jobs/${id}/duplicate`, {
            method: 'POST'
        });
    },

    /**
     * Update job status via PATCH.
     */
    async updateJobStatus(jobId, status) {
        const targetStatus = status.toUpperCase();
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/status`, {
            method: 'PATCH',
            body: { status: targetStatus }
        });
    },

    /**
     * Submit draft for approval.
     */
    async submitForApproval(jobId, notes = '') {
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/submit-approval`, {
            method: 'POST',
            body: { notes }
        });
    },

    /**
     * Pause active job.
     */
    async pauseJob(jobId) {
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/pause`, {
            method: 'POST'
        });
    },

    /**
     * Resume paused job.
     */
    async resumeJob(jobId) {
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/resume`, {
            method: 'POST',
            body: {}
        });
    },

    /**
     * Close job with optional reason.
     */
    async closeJob(jobId, reason = 'Position closed by recruiter') {
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/close`, {
            method: 'POST',
            body: { reason }
        });
    },

    /**
     * Reopen closed job.
     */
    async reopenJob(jobId) {
        return await apiClient.request(`/api/recruiter/jobs/${jobId}/reopen`, {
            method: 'POST',
            body: {}
        });
    },

    /**
     * Get job audit activity.
     */
    async getJobActivity(jobId) {
        const res = await apiClient.request(`/api/recruiter/jobs/${jobId}/activity`);
        return res?.data || [];
    },

    /**
     * Get company recruitment team members.
     */
    async getRecruiterTeam() {
        const res = await apiClient.request('/api/recruiter/team');
        return res?.data || [];
    },

    /**
     * Module 19: Get screening questions for a job.
     */
    async getScreeningQuestions(jobId) {
        const res = await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions`);
        return res?.data || [];
    },

    /**
     * Module 19: Update screening questions for a job.
     */
    async updateScreeningQuestions(jobId, questions = []) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions`, {
            method: 'PUT',
            body: questions
        });
    },

    /**
     * Module 19: Delete screening questions for a job.
     */
    async deleteScreeningQuestions(jobId) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions`, {
            method: 'DELETE'
        });
    },

    /**
     * Module 19: Get available screening templates.
     */
    async getScreeningTemplates() {
        const res = await apiClient.request('/api/v1/jobs/manage/screening-templates');
        return res?.data || [];
    },

    /**
     * Module 19: Apply a screening template to a job.
     */
    async applyScreeningTemplate(jobId, templateId) {
        return await apiClient.request(`/api/v1/jobs/manage/${jobId}/screening-questions/from-template?templateId=${encodeURIComponent(templateId)}`, {
            method: 'POST'
        });
    },

    /**
     * Module 30: Download standard CSV bulk import template.
     */
    async downloadBulkImportTemplate() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/template', {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to download bulk import template');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'jobs_bulk_import_template.csv';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    },

    /**
     * Module 30: Dry-run validate bulk import file.
     */
    async validateBulkImport(file, companyId = null) {
        const formData = new FormData();
        formData.append('file', file);
        if (companyId) formData.append('companyId', companyId);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/validate', {
            method: 'POST',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: formData
        });

        const json = await res.json();
        if (!res.ok) throw new Error(json?.message || 'Failed to validate bulk import file');
        return json?.data;
    },

    /**
     * Module 30: Process bulk import with confirmation.
     */
    async processBulkImport(file, options = {}) {
        const formData = new FormData();
        formData.append('file', file);
        formData.append('importMode', options.importMode || 'CREATE_DRAFT');
        if (options.companyId) formData.append('companyId', options.companyId);
        if (options.skipDuplicates !== undefined) formData.append('skipDuplicates', options.skipDuplicates);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/import', {
            method: 'POST',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: formData
        });

        const json = await res.json();
        if (!res.ok) throw new Error(json?.message || 'Failed to process bulk import');
        return json?.data;
    },

    /**
     * Module 30: Download row errors CSV report for batch.
     */
    async downloadBulkErrorCsv(batchReference, companyId = null) {
        const query = companyId ? `?companyId=${companyId}` : '';
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/jobs/bulk/batches/${batchReference}/errors-csv${query}`, {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to download error report');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${batchReference}_errors.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    },

    /**
     * Module 30: Server-side formula-injection-safe CSV export.
     */
    async exportJobsCsv(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.status && params.status !== 'ALL') queryParams.append('status', params.status);
        if (params.department && params.department !== 'ALL') queryParams.append('department', params.department);
        if (params.location && params.location !== 'ALL') queryParams.append('location', params.location);
        if (params.employmentType && params.employmentType !== 'ALL') queryParams.append('employmentType', params.employmentType);
        if (params.searchTerm) queryParams.append('searchTerm', params.searchTerm);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/jobs/bulk/export?${queryParams.toString()}`, {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to export jobs');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `recruiter_jobs_${new Date().toISOString().split('T')[0]}.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    },

    /**
     * Module 49: Fair Hiring & Blind Screening configuration.
     */
    async getFairHiringConfig(jobId) {
        const res = await apiClient.request(`/api/v1/recruiter/fair-hiring/jobs/${jobId}/config`);
        return res?.data || res;
    },

    async updateFairHiringConfig(jobId, config) {
        return await apiClient.request(`/api/v1/recruiter/fair-hiring/jobs/${jobId}/config`, {
            method: 'PUT',
            body: config
        });
    }
};
