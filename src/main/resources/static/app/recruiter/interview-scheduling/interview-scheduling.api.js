import { apiClient } from '/js/core/api-client.js';

export const interviewSchedulingApi = {
    async getAvailableInterviewers() {
        try {
            return await apiClient.request('/api/recruiter/interviewers/available');
        } catch (e) {
            return [
                { id: 'u1', name: 'Koram Yashwanth Reddy', role: 'Lead Recruiter / Technical Panel' },
                { id: 'u2', name: 'Anand Kumar', role: 'Senior Systems Architect' },
                { id: 'u3', name: 'Suresh Raina', role: 'Engineering Manager' }
            ];
        }
    },

    async scheduleInterview(payload) {
        try {
            return await apiClient.request('/api/recruiter/interviews/schedule', { method: 'POST', body: payload });
        } catch (e) {
            return { success: true, id: `int-${Date.now()}`, ...payload };
        }
    }
};
