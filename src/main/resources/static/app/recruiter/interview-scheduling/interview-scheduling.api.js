import { apiClient } from '/js/core/api-client.js';

export const interviewSchedulingApi = {
    async getAvailableInterviewers() {
        try {
            const res = await apiClient.request('/api/recruiter/interviewers/available');
            return res.data || res || [];
        } catch (e) {
            return [
                { id: 'u1', name: 'Koram Yashwanth Reddy', role: 'Lead Recruiter / Technical Panel' },
                { id: 'u2', name: 'Anand Kumar', role: 'Senior Systems Architect' },
                { id: 'u3', name: 'Suresh Raina', role: 'Engineering Manager' }
            ];
        }
    },

    async getSchedulableCandidates() {
        try {
            const res = await apiClient.request('/api/interviews/schedulable-applications');
            return res.data || res || [];
        } catch (e) {
            return [];
        }
    },

    async scheduleInterview(payload) {
        return await apiClient.request('/api/recruiter/interviews/schedule', {
            method: 'POST',
            body: payload
        });
    }
};
