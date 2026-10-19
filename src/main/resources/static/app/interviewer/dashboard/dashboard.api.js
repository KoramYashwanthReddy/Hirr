import { apiClient } from '/js/core/api-client.js';

/**
 * Module 34: Interviewer Recommendations & Dashboard API Client
 * Connects directly to backend endpoints for assigned interviews,
 * preparation dossiers, checklists, rubrics, and evaluation submissions.
 */
export const dashboardApi = {
    /**
     * Retrieves overall interviewer dashboard KPIs and immediate schedules.
     */
    async getDashboardMetrics() {
        try {
            return await apiClient.request('/api/interviewer/dashboard', { method: 'GET' });
        } catch (e) {
            console.error('Failed to fetch interviewer dashboard metrics:', e);
            return { success: false, data: null };
        }
    },

    /**
     * Retrieves assigned interviews with filtering (upcoming, today, completed) and debounced search.
     */
    async getMyInterviews({ page = 0, size = 10, filter = '', status = '', search = '' } = {}) {
        try {
            const params = new URLSearchParams();
            params.append('page', String(page));
            params.append('size', String(size));
            if (filter) params.append('filter', filter);
            if (status) params.append('status', status);
            if (search) params.append('search', search);

            return await apiClient.request(`/api/interviewer/interviews?${params.toString()}`, { method: 'GET' });
        } catch (e) {
            console.error('Failed to fetch assigned interviews:', e);
            return {
                success: false,
                data: { content: [], totalElements: 0, totalPages: 1 }
            };
        }
    },

    /**
     * Retrieves detailed logistics and candidate overview for a specific interview.
     */
    async getInterviewDetails(id) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${id}`, { method: 'GET' });
        } catch (e) {
            console.error(`Failed to fetch interview #${id} details:`, e);
            return { success: false, data: null };
        }
    },

    /**
     * Retrieves algorithmic preparation recommendations for the authenticated interviewer (Module 20).
     */
    async getInterviewPrepRecommendations(category, priority) {
        try {
            let url = '/api/v1/recommendations/interview-prep?page=0&size=10';
            if (category) url += `&category=${encodeURIComponent(category)}`;
            if (priority) url += `&priority=${encodeURIComponent(priority)}`;
            return await apiClient.request(url, { method: 'GET' });
        } catch (e) {
            console.error('Failed to fetch interview prep recommendations:', e);
            return { success: false, data: { content: [] } };
        }
    },

    /**
     * Retrieves high-level operational overview metrics for interview prep.
     */
    async getInterviewPrepOverview() {
        try {
            return await apiClient.request('/api/v1/recommendations/interview-prep/overview', { method: 'GET' });
        } catch (e) {
            console.error('Failed to fetch interview prep overview:', e);
            return { success: false, data: null };
        }
    },

    /**
     * Retrieves actionable preparation dossier for an interview, including candidate profile
     * briefing, question prompts, rubric dimensions, and checklist status.
     */
    async getPreparationDossier(interviewId) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/prep-dossier`, { method: 'GET' });
        } catch (e) {
            console.error(`Failed to fetch prep dossier for interview #${interviewId}:`, e);
            // Fallback to Module 20 direct endpoint
            try {
                return await apiClient.request(`/api/v1/recommendations/interview-prep/interviews/${interviewId}`, { method: 'GET' });
            } catch (err2) {
                return { success: false, data: null };
            }
        }
    },

    /**
     * Persistently saves the interviewer's preparation checklist progress.
     */
    async updatePrepChecklist(interviewId, checklistData) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/checklist`, {
                method: 'PATCH',
                body: checklistData
            });
        } catch (e) {
            console.error(`Failed to update checklist for interview #${interviewId}:`, e);
            return { success: false, message: e.message || 'Checklist update failed' };
        }
    },

    /**
     * Submits authoritative scorecard evaluation for an assigned interview.
     */
    async submitEvaluation(interviewId, evaluationData) {
        return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, {
            method: 'POST',
            body: evaluationData
        });
    },

    /**
     * Retrieves previously submitted evaluation for an interview.
     */
    async getEvaluation(interviewId) {
        try {
            return await apiClient.request(`/api/interviewer/interviews/${interviewId}/evaluation`, { method: 'GET' });
        } catch (e) {
            return { success: false, data: null };
        }
    },

    /**
     * Dismisses an interview preparation recommendation card with suppression reason.
     */
    async dismissRecommendation(recommendationId, reason = 'Dismissed by interviewer') {
        return await apiClient.request(`/api/v1/recommendations/interview-prep/${encodeURIComponent(recommendationId)}/dismiss?reason=${encodeURIComponent(reason)}`, {
            method: 'POST'
        });
    }
};
