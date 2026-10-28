import { apiClient } from '/js/core/api-client.js';

export const decisionsApi = {
    /**
     * Get list of hiring decisions
     */
    async getDecisions(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            const res = await apiClient.request(`/api/recruitment/decisions?${query}`);
            if (res && res.data) {
                return res.data.content || res.data;
            }
            return res?.content || res || [];
        } catch (e) {
            console.warn('[DecisionsApi] Fetch failed, returning sample records:', e);
            return [
                {
                    id: 1,
                    applicationId: 101,
                    candidateName: 'Rahul Sharma',
                    jobTitle: 'Senior Java Developer',
                    decision: 'APPROVED',
                    approvalStatus: 'PENDING_APPROVAL',
                    recommendationScore: 4.8,
                    rationale: 'Exceptional system design and problem solving performance.',
                    requiresExecutiveApproval: true
                },
                {
                    id: 2,
                    applicationId: 102,
                    candidateName: 'Priya Mehta',
                    jobTitle: 'Frontend Engineer',
                    decision: 'APPROVED',
                    approvalStatus: 'APPROVED',
                    recommendationScore: 4.5,
                    rationale: 'Strong web architecture, clean code practices.',
                    requiresExecutiveApproval: false
                },
                {
                    id: 3,
                    applicationId: 103,
                    candidateName: 'Amit Singh',
                    jobTitle: 'DevOps Engineer',
                    decision: 'ADDITIONAL_REVIEW_REQUIRED',
                    approvalStatus: 'NOT_REQUIRED',
                    recommendationScore: 3.2,
                    rationale: 'Need second opinion on cloud infrastructure architecture.',
                    requiresExecutiveApproval: false
                }
            ];
        }
    },

    /**
     * Record a new hiring decision
     */
    async recordDecision(payload) {
        return await apiClient.request('/api/recruitment/decisions', {
            method: 'POST',
            body: payload
        });
    },

    /**
     * Approve or reject a hiring decision
     */
    async evaluateApproval(decisionId, approved, notes) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/approve`, {
            method: 'POST',
            body: { approved, notes }
        });
    },

    /**
     * Authorized executive override of a hiring decision
     */
    async overrideDecision(decisionId, newDecision, reason) {
        return await apiClient.request(`/api/recruitment/decisions/${decisionId}/override`, {
            method: 'POST',
            body: { newDecision, reason }
        });
    },

    /**
     * Get workflow summary metrics
     */
    async getWorkflowSummary() {
        try {
            const res = await apiClient.request('/api/recruitment/tasks/summary');
            return res?.data || null;
        } catch (e) {
            return null;
        }
    },

    /**
     * Get SLA metrics
     */
    async getSlaMetrics() {
        try {
            const res = await apiClient.request('/api/recruitment/tasks/sla');
            return res?.data || null;
        } catch (e) {
            return null;
        }
    }
};
