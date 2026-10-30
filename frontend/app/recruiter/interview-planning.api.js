import { apiClient } from '/js/core/api-client.js';

export const interviewPlanningApi = {

    /**
     * Create an interview plan
     */
    async createPlan(planData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request('/api/recruitment/interviews/plans', {
            method: 'POST',
            headers,
            body: planData
        });
        return res?.data || res;
    },

    /**
     * Get an interview plan by ID
     */
    async getPlan(planId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}`, {
            method: 'GET',
            headers
        });
        return res?.data || res;
    },

    /**
     * List interview plans
     */
    async listPlans(jobId = null, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        let url = '/api/recruitment/interviews/plans';
        if (jobId) url += `?jobId=${jobId}`;
        const res = await apiClient.request(url, {
            method: 'GET',
            headers
        });
        return res?.data || (Array.isArray(res) ? res : []);
    },

    /**
     * Activate an interview plan
     */
    async activatePlan(planId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/activate`, {
            method: 'POST',
            headers
        });
        return res?.data || res;
    },

    /**
     * Archive an interview plan
     */
    async archivePlan(planId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/archive`, {
            method: 'POST',
            headers
        });
        return res?.data || res;
    },

    /**
     * Add round to plan
     */
    async addRound(planId, roundData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/rounds`, {
            method: 'POST',
            headers,
            body: roundData
        });
        return res?.data || res;
    },

    /**
     * Update round in plan
     */
    async updateRound(planId, roundId, roundData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/rounds/${roundId}`, {
            method: 'PUT',
            headers,
            body: roundData
        });
        return res?.data || res;
    },

    /**
     * Delete round from plan
     */
    async deleteRound(planId, roundId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/rounds/${roundId}`, {
            method: 'DELETE',
            headers
        });
        return res?.data || res;
    },

    /**
     * Reorder rounds in plan
     */
    async reorderRounds(planId, roundIds, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/plans/${planId}/rounds/reorder`, {
            method: 'PUT',
            headers,
            body: { roundIds }
        });
        return res?.data || res;
    },

    /**
     * Plan interview instance for candidate application
     */
    async planInterviewForApplication(applicationId, interviewData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/applications/${applicationId}/plan-interview`, {
            method: 'POST',
            headers,
            body: interviewData
        });
        return res?.data || res;
    },

    /**
     * Assign interviewer to interview
     */
    async assignInterviewer(interviewId, assignmentData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/${interviewId}/assign`, {
            method: 'POST',
            headers,
            body: assignmentData
        });
        return res?.data || res;
    },

    /**
     * Reassign interviewer
     */
    async reassignInterviewer(interviewId, assignmentId, reassignData, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/${interviewId}/reassign/${assignmentId}`, {
            method: 'PUT',
            headers,
            body: reassignData
        });
        return res?.data || res;
    },

    /**
     * Remove assignment
     */
    async removeAssignment(interviewId, assignmentId, reason = 'Unassigned by recruiter', companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        let url = `/api/recruitment/interviews/${interviewId}/assignments/${assignmentId}`;
        if (reason) url += `?reason=${encodeURIComponent(reason)}`;
        const res = await apiClient.request(url, {
            method: 'DELETE',
            headers
        });
        return res?.data || res;
    },

    /**
     * List assignments for interview
     */
    async getInterviewAssignments(interviewId, companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request(`/api/recruitment/interviews/${interviewId}/assignments`, {
            method: 'GET',
            headers
        });
        return res?.data || (Array.isArray(res) ? res : []);
    },

    /**
     * Get eligible interviewers for company
     */
    async getEligibleInterviewers(companyId = null) {
        const headers = companyId ? { 'X-Company-Id': companyId } : {};
        const res = await apiClient.request('/api/recruitment/interviews/eligible-interviewers', {
            method: 'GET',
            headers
        });
        return res?.data || (Array.isArray(res) ? res : []);
    }
};

