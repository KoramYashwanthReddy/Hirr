import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const hiringManagerApi = {
    /**
     * Retrieves genuine hiring manager dashboard overview metrics and pipeline stage distribution.
     */
    async getDashboard() {
        return await apiClient.request('/api/hiring-manager/dashboard', { method: 'GET' });
    },

    /**
     * Retrieves active job openings authorized for the hiring manager.
     */
    async getPositions(page = 0, size = 10) {
        return await apiClient.request(`/api/hiring-manager/positions?page=${page}&size=${size}`, { method: 'GET' });
    },

    /**
     * Retrieves candidate applications, optionally filtered by application status.
     */
    async getApplications(page = 0, size = 10, status = '') {
        let url = `/api/hiring-manager/applications?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        return await apiClient.request(url, { method: 'GET' });
    },

    /**
     * Submits an executive hiring decision (OFFER, SHORTLISTED, REJECTED, HIRED) with feedback notes.
     */
    async submitDecision(applicationId, status, feedback) {
        return await apiClient.request(`/api/hiring-manager/applications/${applicationId}/decision`, {
            method: 'PUT',
            body: { status, feedback }
        });
    },

    /**
     * Retrieves completed interview scorecards and panel evaluations for an application.
     */
    async getEvaluations(applicationId) {
        return await apiClient.request(`/api/hiring-manager/applications/${applicationId}/evaluations`, { method: 'GET' });
    },

    /**
     * Module 19: Retrieves productivity overview and operational bottleneck counts.
     */
    async getHiringActionsOverview() {
        return await apiClient.request('/api/v1/recommendations/hiring-actions/overview', { method: 'GET' });
    },

    /**
     * Module 19: Retrieves prioritized hiring action recommendations.
     */
    async getHiringActions(params = {}) {
        const cleanParams = {};
        for (const [key, value] of Object.entries(params)) {
            if (value !== undefined && value !== null && value !== '') {
                cleanParams[key] = value;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        return await apiClient.request(`/api/v1/recommendations/hiring-actions${query ? '?' + query : ''}`, { method: 'GET' });
    },

    /**
     * Module 19: Dismisses a recommended hiring action.
     */
    async dismissHiringAction(actionId, reason = 'Dismissed by Hiring Manager') {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return await apiClient.request(`/api/v1/recommendations/hiring-actions/${actionId}/dismiss${query}`, { method: 'POST' });
    },

    /**
     * Module 19: Marks a hiring action as in progress.
     */
    async startHiringAction(actionId) {
        return await apiClient.request(`/api/v1/recommendations/hiring-actions/${actionId}/start`, { method: 'POST' });
    },

    /**
     * Module 20: Retrieves pending hiring manager decisions.
     */
    async getHiringManagerDecisions(page = 0, size = 10) {
        return await apiClient.request(`/api/v1/recommendations/interview-prep/hiring-manager?page=${page}&size=${size}`, { method: 'GET' });
    },

    /**
     * Module 17/30: Discovers candidates matching requirements or specific job.
     */
    async getCandidateRecommendations(params = {}) {
        const cleanParams = {};
        for (const [key, value] of Object.entries(params)) {
            if (value !== undefined && value !== null && value !== '') {
                cleanParams[key] = value;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        return await apiClient.request(`/api/v1/recommendations/candidates${query ? '?' + query : ''}`, { method: 'GET' });
    },

    /**
     * Module 16: Evaluates candidate pool compatibility for a specific job requisition.
     */
    async getJobCompatibleCandidates(jobId, page = 0, size = 10) {
        return await apiClient.request(`/api/v1/recommendations/match/jobs/${jobId}/candidates?page=${page}&size=${size}`, { method: 'GET' });
    },

    /**
     * Module 32: Bookmarks/saves a candidate recommendation.
     */
    async saveCandidate(candidateId, jobId = null) {
        const query = jobId ? `?jobId=${jobId}` : '';
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save${query}`, { method: 'POST' });
    },

    /**
     * Module 32: Un-saves candidate recommendation.
     */
    async unsaveCandidate(candidateId) {
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/save`, { method: 'DELETE' });
    },

    /**
     * Module 32: Dismisses candidate recommendation.
     */
    async dismissCandidate(candidateId, body = {}) {
        return await apiClient.request(`/api/v1/recommendations/candidates/${candidateId}/dismiss`, {
            method: 'POST',
            body
        });
    },

    // ─────────────────────────────────────────────────────────────────────────
    // MODULE 13: JOB REQUISITIONS & APPROVAL WORKFLOW
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Retrieves paginated job requisitions for the hiring manager's company.
     */
    async getRequisitions(params = {}) {
        const cleanParams = {};
        for (const [key, value] of Object.entries(params)) {
            if (value !== undefined && value !== null && value !== '') {
                cleanParams[key] = value;
            }
        }
        const query = new URLSearchParams(cleanParams).toString();
        return await apiClient.request(`/api/hiring-manager/requisitions${query ? '?' + query : ''}`, { method: 'GET' });
    },

    /**
     * Retrieves full requisition details by ID.
     */
    async getRequisition(id) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}`, { method: 'GET' });
    },

    /**
     * Creates a new job requisition draft.
     */
    async createRequisition(data) {
        return await apiClient.request('/api/hiring-manager/requisitions', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Updates an existing job requisition in DRAFT or CHANGES_REQUESTED status.
     */
    async updateRequisition(id, data) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}`, {
            method: 'PUT',
            body: data
        });
    },

    /**
     * Submits a draft requisition for administrative approval.
     */
    async submitRequisition(id, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/submit`, {
            method: 'POST',
            body: version !== null ? { version } : {}
        });
    },

    /**
     * Resubmits a requisition after addressing requested changes.
     */
    async resubmitRequisition(id, data = {}) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/resubmit`, {
            method: 'POST',
            body: data
        });
    },

    /**
     * Commences/claims review on a submitted requisition.
     */
    async startReview(id, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/review`, {
            method: 'POST',
            body: version !== null ? { version } : {}
        });
    },

    /**
     * Approves a requisition (Company Owner or Company Admin only).
     */
    async approveRequisition(id, notes = '', version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/approve`, {
            method: 'POST',
            body: { notes, version }
        });
    },

    /**
     * Rejects a requisition with mandatory reason.
     */
    async rejectRequisition(id, reason, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/reject`, {
            method: 'POST',
            body: { reason, version }
        });
    },

    /**
     * Requests changes on a requisition with mandatory feedback.
     */
    async requestChanges(id, feedback, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/request-changes`, {
            method: 'POST',
            body: { feedback, version }
        });
    },

    /**
     * Cancels a requisition.
     */
    async cancelRequisition(id, reason = '', version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/cancel`, {
            method: 'POST',
            body: { reason, version }
        });
    },

    /**
     * Converts an approved requisition into a canonical job posting.
     */
    async convertToJobPosting(id, publishImmediately = false) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/convert-job?publishImmediately=${publishImmediately}`, {
            method: 'POST'
        });
    },

    /**
     * Retrieves the audit history timeline for a requisition.
     */
    async getRequisitionAudits(id) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/activity`, { method: 'GET' });
    },

    /**
     * MODULE 61: Retrieves sequential approval stages for a requisition.
     */
    async getApprovalStages(id) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/approval-stages`, { method: 'GET' });
    },

    /**
     * MODULE 61: Approves a specific sequential approval stage.
     */
    async approveApprovalStage(id, stageOrder, notes = '', version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/approval-stages/${stageOrder}/approve`, {
            method: 'POST',
            body: { notes, version }
        });
    },

    /**
     * MODULE 61: Rejects a specific sequential approval stage with mandatory reason.
     */
    async rejectApprovalStage(id, stageOrder, reason, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/approval-stages/${stageOrder}/reject`, {
            method: 'POST',
            body: { notes: reason, reason, version }
        });
    },

    /**
     * MODULE 61: Requests changes on a specific sequential approval stage with feedback.
     */
    async requestChangesApprovalStage(id, stageOrder, feedback, version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/approval-stages/${stageOrder}/request-changes`, {
            method: 'POST',
            body: { notes: feedback, reason: feedback, version }
        });
    },

    /**
     * MODULE 61: Retrieves authoritative headcount and vacancy tracking summary.
     */
    async getHeadcountSummary(id) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/headcount-summary`, { method: 'GET' });
    },

    /**
     * MODULE 61: Closes a requisition when position is fulfilled or cancelled.
     */
    async closeRequisition(id, reason = '', version = null) {
        return await apiClient.request(`/api/hiring-manager/requisitions/${id}/close`, {
            method: 'POST',
            body: { reason, version }
        });
    },

    /**
     * MODULE 61: Retrieves company requisition workflow templates.
     */
    async getWorkflowTemplates() {
        return await apiClient.request('/api/hiring-manager/requisitions/workflows/templates', { method: 'GET' });
    },

    /**
     * MODULE 61: Creates or updates a company requisition workflow template.
     */
    async saveWorkflowTemplate(data) {
        return await apiClient.request('/api/hiring-manager/requisitions/workflows/templates', {
            method: 'POST',
            body: data
        });
    },

    /**
     * Retrieves active company members for recruiter assignment.
     */
    async getRecruiterTeam() {
        return await apiClient.request('/api/recruiter/team', { method: 'GET' });
    }
};


export const authApi = {
    async getOnboardingStatus() {
        try {
            return await apiClient.request('/api/users/me/onboarding', { method: 'GET' });
        } catch { return null; }
    },
    logout() {
        storage.clearAuth();
        window.location.replace('/auth/login/');
    }
};

if (typeof window !== 'undefined') {
    window.HiringManagerApi = {
        ...hiringManagerApi,
        getRequisitionDashboard: () => hiringManagerApi.getDashboard(),
        searchRequisitions: (params) => hiringManagerApi.getRequisitions(params),
        startRequisitionReview: (id, version) => hiringManagerApi.startReview(id, version),
        decideRequisition: async (id, payload) => {
            if (payload.action === 'APPROVE') return hiringManagerApi.approveRequisition(id, payload.notes, payload.version);
            if (payload.action === 'REJECT') return hiringManagerApi.rejectRequisition(id, payload.reason || payload.notes, payload.version);
            if (payload.action === 'REQUEST_CHANGES') return hiringManagerApi.requestChanges(id, payload.feedback || payload.notes, payload.version);
        }
    };
}
