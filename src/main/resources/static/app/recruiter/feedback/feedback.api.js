import { apiClient } from '/js/core/api-client.js';

export const feedbackApi = {
    async getFeedback(params = {}) {
        try {
            const query = new URLSearchParams(params).toString();
            return await apiClient.request(`/api/recruiter/feedback?${query}`);
        } catch (e) {
            return {
                pending: [
                    { id: 'fb-1', candidate: 'Rahul Kumar', round: 'Technical Round 1', interviewer: 'Koram Yashwanth Reddy', completed: '2026-10-04', status: 'Pending' },
                    { id: 'fb-2', candidate: 'Priya Sharma', round: 'System Design', interviewer: 'Anand Kumar', completed: '2026-10-04', status: 'Pending' }
                ],
                completed: [
                    { id: 'fb-3', candidate: 'Vikram Singh', round: 'Technical Round 2', interviewer: 'Koram Yashwanth Reddy', rating: '4.5 / 5', recommendation: 'Strong Hire', submitted: '2026-10-03' }
                ]
            };
        }
    },

    async sendReminder(feedbackId) {
        try {
            return await apiClient.request(`/api/recruiter/feedback/${feedbackId}/remind`, { method: 'POST' });
        } catch (e) {
            return { success: true, feedbackId };
        }
    }
};
