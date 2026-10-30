import { apiClient } from '/js/core/api-client.js';

export const decisionsApi = {
    /**
     * Fetch paginated hiring decisions with status filtering
     */
    async getDecisions(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = query ? `/api/recruitment/decisions?${query}` : '/api/recruitment/decisions';
        return await apiClient.request(url);
    },

    /**
     * Fetch pending approvals for current user
     */
    async getPendingApprovals(page = 0, size = 10) {
        return await apiClient.request(`/api/recruitment/decisions/pending-approvals?page=${page}&size=${size}`);
    },

    /**
     * Fetch decision details by ID
     */
    async getDecisionById(decisionId) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}`);
    },

    /**
     * Fetch decision action audit history
     */
    async getDecisionHistory(decisionId) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/history`);
    },

    /**
     * Check decision eligibility for application
     */
    async evaluateEligibility(applicationId) {
        return await apiClient.request(`/api/recruitment/decisions/eligibility?applicationId=${applicationId}`);
    },

    /**
     * Submit authoritative hiring decision
     */
    async recordDecision(decisionData) {
        return await apiClient.request('/api/recruitment/decisions', {
            method: 'POST',
            body: JSON.stringify(decisionData)
        });
    },

    /**
     * Save decision draft
     */
    async saveDraft(decisionData) {
        return await apiClient.request('/api/recruitment/decisions/draft', {
            method: 'POST',
            body: JSON.stringify(decisionData)
        });
    },

    /**
     * Approve hiring decision
     */
    async approveDecision(decisionId, approvalData) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/approve`, {
            method: 'POST',
            body: JSON.stringify(approvalData)
        });
    },

    /**
     * Reject hiring decision
     */
    async rejectDecision(decisionId, reason) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/reject`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    },

    /**
     * Return hiring decision for revision
     */
    async returnForRevision(decisionId, reason) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/return`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    },

    /**
     * Override hiring decision (Super Admin / Company Owner)
     */
    async overrideDecision(decisionId, overrideData) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/override`, {
            method: 'POST',
            body: JSON.stringify(overrideData)
        });
    }
};

