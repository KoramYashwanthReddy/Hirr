import { apiClient } from '/js/core/api-client.js';

export const feedbackApi = {
    /**
     * Get pending and completed interviewer feedback dashboard with SLA status
     */
    async getFeedback(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = query ? `/api/recruiter/feedback?${query}` : '/api/recruiter/feedback';
        return await apiClient.request(url);
    },

    /**
     * Send notification reminder to interviewer for pending evaluation
     */
    async sendReminder(interviewId) {
        return await apiClient.request(`/api/recruiter/feedback/${interviewId}/remind`, { method: 'POST' });
    },

    /**
     * Get multi-round consolidated evaluation and consensus score for an application
     */
    async getConsolidatedEvaluation(applicationId) {
        return await apiClient.request(`/api/recruiter/feedback/applications/${applicationId}/consolidated`);
    }
};
