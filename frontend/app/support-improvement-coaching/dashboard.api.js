// frontend/app/support-improvement-coaching/dashboard.api.js
// API client for HirrApp Module 90 - Quality Improvement Plans, Agent Coaching & Support Process Optimization

const BASE_PATH = '/api/v1/support/improvement';

async function fetchJson(url, options = {}) {
    const defaultHeaders = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };

    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    if (token) {
        defaultHeaders['Authorization'] = `Bearer ${token}`;
    }

    const response = await fetch(url, {
        ...options,
        headers: {
            ...defaultHeaders,
            ...options.headers
        }
    });

    if (!response.ok) {
        let errorDetails;
        try {
            errorDetails = await response.json();
        } catch (e) {
            errorDetails = { message: response.statusText };
        }
        const error = new Error(errorDetails.message || `HTTP error ${response.status}`);
        error.status = response.status;
        error.details = errorDetails;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
}

export const ImprovementCoachingApi = {
    // Executive Dashboard
    async getDashboard(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/dashboard${qs ? '?' + qs : ''}`);
    },

    // Improvement Plans
    async searchPlans(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.status) query.set('status', params.status);
        if (params.planType) query.set('planType', params.planType);
        if (params.targetAgentId) query.set('targetAgentId', params.targetAgentId);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/plans${qs ? '?' + qs : ''}`);
    },

    async getPlan(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}`);
    },

    async createPlan(payload) {
        return fetchJson(`${BASE_PATH}/plans`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updatePlan(planId, payload) {
        return fetchJson(`${BASE_PATH}/plans/${planId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async submitPlan(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/submit`, { method: 'POST' });
    },

    async approvePlan(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/approve`, { method: 'POST' });
    },

    async rejectPlan(planId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return fetchJson(`${BASE_PATH}/plans/${planId}/reject${query}`, { method: 'POST' });
    },

    async activatePlan(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/activate`, { method: 'POST' });
    },

    async holdPlan(planId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return fetchJson(`${BASE_PATH}/plans/${planId}/hold${query}`, { method: 'POST' });
    },

    async resumePlan(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/resume`, { method: 'POST' });
    },

    async cancelPlan(planId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return fetchJson(`${BASE_PATH}/plans/${planId}/cancel${query}`, { method: 'POST' });
    },

    async completePlan(planId, payload) {
        const query = new URLSearchParams();
        if (payload.completionSummary) query.set('completionSummary', payload.completionSummary);
        if (payload.overallOutcome) query.set('overallOutcome', payload.overallOutcome);
        return fetchJson(`${BASE_PATH}/plans/${planId}/complete?${query.toString()}`, { method: 'POST' });
    },

    // Objectives & Actions
    async addObjective(planId, payload) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/objectives`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getObjectives(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/objectives`);
    },

    async addAction(planId, payload) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/actions`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateActionStatus(actionId, payload) {
        return fetchJson(`${BASE_PATH}/actions/${actionId}/status`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async searchActions(params = {}) {
        const query = new URLSearchParams();
        if (params.assignedOwnerId) query.set('assignedOwnerId', params.assignedOwnerId);
        if (params.status) query.set('status', params.status);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/actions${qs ? '?' + qs : ''}`);
    },

    // Coaching Sessions
    async scheduleCoaching(payload) {
        return fetchJson(`${BASE_PATH}/coaching/sessions`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getCoachingSession(sessionId) {
        return fetchJson(`${BASE_PATH}/coaching/sessions/${sessionId}`);
    },

    async rescheduleCoaching(sessionId, payload) {
        const query = new URLSearchParams();
        query.set('newStart', payload.newStart);
        query.set('newEnd', payload.newEnd);
        if (payload.reason) query.set('reason', payload.reason);
        return fetchJson(`${BASE_PATH}/coaching/sessions/${sessionId}/reschedule?${query.toString()}`, { method: 'POST' });
    },

    async cancelCoaching(sessionId, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return fetchJson(`${BASE_PATH}/coaching/sessions/${sessionId}/cancel${query}`, { method: 'POST' });
    },

    async completeCoaching(sessionId, payload) {
        return fetchJson(`${BASE_PATH}/coaching/sessions/${sessionId}/complete`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async searchCoachingSessions(params = {}) {
        const query = new URLSearchParams();
        if (params.coachId) query.set('coachId', params.coachId);
        if (params.agentId) query.set('agentId', params.agentId);
        if (params.status) query.set('status', params.status);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/coaching/sessions${qs ? '?' + qs : ''}`);
    },

    // Evidence
    async attachEvidence(planId, payload) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/evidence`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getEvidence(planId) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/evidence`);
    },

    // Assessments
    async recordAssessment(planId, payload) {
        return fetchJson(`${BASE_PATH}/plans/${planId}/assessments`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async verifyAssessment(assessmentId, payload) {
        return fetchJson(`${BASE_PATH}/assessments/${assessmentId}/verify`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async searchAssessments(params = {}) {
        const query = new URLSearchParams();
        if (params.planId) query.set('planId', params.planId);
        if (params.verificationStatus) query.set('verificationStatus', params.verificationStatus);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/assessments${qs ? '?' + qs : ''}`);
    },

    // Process Optimization Initiatives
    async createProcessProposal(payload) {
        return fetchJson(`${BASE_PATH}/process/proposals`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getProcessInitiative(initiativeId) {
        return fetchJson(`${BASE_PATH}/process/proposals/${initiativeId}`);
    },

    async reviewProcessProposal(initiativeId, payload) {
        return fetchJson(`${BASE_PATH}/process/proposals/${initiativeId}/review`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async startPilot(initiativeId) {
        return fetchJson(`${BASE_PATH}/process/proposals/${initiativeId}/pilot`, { method: 'POST' });
    },

    async completeProcessInitiative(initiativeId, outcomeSummary) {
        const query = outcomeSummary ? `?outcomeSummary=${encodeURIComponent(outcomeSummary)}` : '';
        return fetchJson(`${BASE_PATH}/process/proposals/${initiativeId}/complete${query}`, { method: 'POST' });
    },

    async rollbackProcessInitiative(initiativeId, payload) {
        return fetchJson(`${BASE_PATH}/process/proposals/${initiativeId}/rollback`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async searchProcessInitiatives(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.status) query.set('status', params.status);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/process/proposals${qs ? '?' + qs : ''}`);
    }
};

